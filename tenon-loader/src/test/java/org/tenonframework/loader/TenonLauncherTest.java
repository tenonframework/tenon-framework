package org.tenonframework.loader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests for executable jar and exploded directory launching.
 */
class TenonLauncherTest {

    @TempDir
    Path temp;

    @Test
    void launchesExecutableJarWithNestedResources() throws Exception {
        Path jar = createExecutableJar("demo-app.jar");
        Path output = temp.resolve("out.txt");

        TenonLauncher.launch(jar, new String[]{output.toString(), "--app.port=9090"});

        String body = Files.readString(output, StandardCharsets.UTF_8);
        assertTrue(body.contains("args=" + output + ",--app.port=9090"), body);
        assertTrue(body.contains("resource=true"), body);
        assertTrue(body.contains("services=1"), body);
        assertTrue(body.contains("loader=" + TenonClassLoader.class.getName()), body);
    }

    @Test
    void launchesExplodedLayerDirectory() throws Exception {
        Path jar = createExecutableJar("exploded-app.jar");
        Path dest = temp.resolve("extracted");
        LayerExtractor.run(jar, new String[]{"extract", "--layers", "--destination", dest.toString()});

        Map<String, List<String>> layers = LayerExtractor.readLayers(jar);
        assertEquals(List.of("loader", "dependencies", "application"), List.copyOf(layers.keySet()));

        Path root = temp.resolve("exploded");
        for (String layer : layers.keySet()) {
            copyRecursive(dest.resolve(layer), root);
        }
        Path output = temp.resolve("exploded-out.txt");
        TenonLauncher.launch(root, new String[]{output.toString(), "exploded"});

        String body = Files.readString(output, StandardCharsets.UTF_8);
        assertTrue(body.contains("resource=true"), body);
        assertTrue(body.contains("services=1"), body);
        assertTrue(body.contains("args=" + output + ",exploded"), body);
    }

    @Test
    void launchesExternalLayoutAndScansAdditionalLibraries() throws Exception {
        Path base = temp.resolve("external");
        Path lib = base.resolve("lib");
        createLibJar(lib, "demo-lib.jar", Map.of(
                "demo.txt", "demo",
                "META-INF/services/com.example.DemoSpi", "org.example.DemoImpl"));
        createLibJar(lib, "extra-lib.jar", Map.of("extra.txt", "extra"));
        Path jar = createExternalJar(base, "app.jar",
                "org.tenonframework.loader.fixture.DemoMain",
                List.of("demo-lib.jar"), "lib");
        Path output = temp.resolve("external-out.txt");

        TenonLauncher.launch(jar, new String[]{output.toString(), "external"});

        String body = Files.readString(output, StandardCharsets.UTF_8);
        assertTrue(body.contains("args=" + output + ",external"), body);
        assertTrue(body.contains("resource=true"), body);
        assertTrue(body.contains("extra=true"), body);
        assertTrue(body.contains("services=1"), body);
        assertTrue(body.contains("loader=" + TenonClassLoader.class.getName()), body);
    }

    @Test
    void loadsLibraryAtRuntime() throws Exception {
        Path base = temp.resolve("dynamic");
        Files.createDirectories(base.resolve("lib"));
        Path lateJar = temp.resolve("late.jar");
        createLibJar(temp, "late.jar", Map.of("late.txt", "late"));
        Path jar = createExternalJar(base, "app.jar",
                "org.tenonframework.loader.fixture.DynamicLoadMain", List.of(), "lib");
        Path output = temp.resolve("dynamic-out.txt");

        TenonLauncher.launch(jar, new String[]{output.toString(), lateJar.toString()});

        String body = Files.readString(output, StandardCharsets.UTF_8);
        assertTrue(body.contains("loaded=true"), body);
        assertTrue(body.contains("duplicate=false"), body);
        assertTrue(body.contains("resource=true"), body);
    }

    @Test
    void supportsLibraryDirectoryOverride() throws Exception {
        Path base = temp.resolve("override/app");
        Path custom = temp.resolve("custom-libs");
        createLibJar(custom, "demo-lib.jar", Map.of(
                "demo.txt", "demo",
                "META-INF/services/com.example.DemoSpi", "org.example.DemoImpl"));
        Path jar = createExternalJar(base, "app.jar",
                "org.tenonframework.loader.fixture.DemoMain",
                List.of("demo-lib.jar"), "lib");
        Path output = temp.resolve("override-out.txt");

        System.setProperty(TenonLauncher.LIB_PROPERTY, custom.toString());
        try {
            TenonLauncher.launch(jar, new String[]{output.toString(), "override"});
        } finally {
            System.clearProperty(TenonLauncher.LIB_PROPERTY);
        }

        String body = Files.readString(output, StandardCharsets.UTF_8);
        assertTrue(body.contains("resource=true"), body);
        assertTrue(body.contains("services=1"), body);
    }

    @Test
    void failsWhenExternalLibraryDirectoryIsMissing() throws Exception {
        Path base = temp.resolve("missing");
        Path jar = createExternalJar(base, "app.jar",
                "org.tenonframework.loader.fixture.DemoMain", List.of(), "lib");

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> TenonLauncher.launch(jar, new String[]{"unused"}));
        assertTrue(error.getMessage().contains("External library directory not found"),
                error.getMessage());
    }

    @Test
    void parsesLayerIndex() {
        Map<String, List<String>> layers = LayerExtractor.parse("""
                - "dependencies":
                  - "BOOT-INF/lib/a.jar"
                - "application":
                  - "BOOT-INF/classes/"
                """);
        assertEquals(List.of("BOOT-INF/lib/a.jar"), layers.get("dependencies"));
        assertEquals(List.of("BOOT-INF/classes/"), layers.get("application"));
    }

    private Path createExecutableJar(String fileName) throws IOException {
        Path jar = temp.resolve(fileName);
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, TenonLauncher.class.getName());
        manifest.getMainAttributes().putValue(TenonLauncher.START_CLASS,
                "org.tenonframework.loader.fixture.DemoMain");

        Path nested = temp.resolve("demo-lib.jar");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(nested))) {
            writeEntry(out, "demo.txt", "demo");
            writeEntry(out, "META-INF/services/com.example.DemoSpi", "org.example.DemoImpl");
        }

        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar), manifest)) {
            addClasses(out, Path.of("target/classes"), "");
            addClasses(out, Path.of("target/test-classes"), "BOOT-INF/classes/");
            byte[] libBytes = Files.readAllBytes(nested);
            out.putNextEntry(new JarEntry("BOOT-INF/lib/demo-lib.jar"));
            out.write(libBytes);
            out.closeEntry();
            writeEntry(out, "BOOT-INF/classpath.idx", "demo-lib.jar\n");
            writeEntry(out, "BOOT-INF/layers.idx", """
                    - "loader":
                      - "org/tenonframework/loader/"
                    - "dependencies":
                      - "BOOT-INF/lib/demo-lib.jar"
                    - "application":
                      - "BOOT-INF/classes/"
                      - "BOOT-INF/classpath.idx"
                      - "BOOT-INF/layers.idx"
                      - "META-INF/MANIFEST.MF"
                    """);
        }
        return jar;
    }

    private Path createExternalJar(Path base, String fileName, String startClass,
                                   List<String> classpathIndex, String libName) throws IOException {
        Files.createDirectories(base);
        Path jar = base.resolve(fileName);
        Manifest manifest = new Manifest();
        Attributes attributes = manifest.getMainAttributes();
        attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attributes.put(Attributes.Name.MAIN_CLASS, TenonLauncher.class.getName());
        attributes.putValue(TenonLauncher.START_CLASS, startClass);
        attributes.putValue(TenonLauncher.LAYOUT, TenonLauncher.LAYOUT_EXTERNAL);
        attributes.putValue(TenonLauncher.LIB_DIRECTORY, libName);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar), manifest)) {
            addClasses(out, Path.of("target/classes"), "");
            addClasses(out, Path.of("target/test-classes"), "BOOT-INF/classes/");
            if (!classpathIndex.isEmpty()) {
                writeEntry(out, "BOOT-INF/classpath.idx",
                        String.join("\n", classpathIndex) + "\n");
            }
        }
        return jar;
    }

    private static void createLibJar(Path dir, String name, Map<String, String> entries)
            throws IOException {
        Files.createDirectories(dir);
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(dir.resolve(name)))) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                writeEntry(out, entry.getKey(), entry.getValue());
            }
        }
    }

    private static void addClasses(JarOutputStream out, Path root, String prefix) throws IOException {
        if (!Files.isDirectory(root)) {
            return;
        }
        List<Path> files = new ArrayList<>();
        try (var stream = Files.walk(root)) {
            stream.forEach(files::add);
        }
        for (Path file : files) {
            String relative = root.relativize(file).toString().replace('\\', '/');
            String name = prefix + relative;
            if (Files.isDirectory(file)) {
                out.putNextEntry(new JarEntry(name.endsWith("/") ? name : name + "/"));
                out.closeEntry();
            } else if (name.endsWith(".class") || name.startsWith("BOOT-INF/")) {
                out.putNextEntry(new JarEntry(name));
                out.write(Files.readAllBytes(file));
                out.closeEntry();
            }
        }
    }

    private static void writeEntry(ZipOutputStream out, String name, String content) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(content.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    private static void copyRecursive(Path source, Path target) throws IOException {
        Files.createDirectories(target);
        try (var stream = Files.list(source)) {
            for (Path child : stream.toList()) {
                if (Files.isDirectory(child)) {
                    copyRecursive(child, target.resolve(child.getFileName()));
                } else {
                    Files.copy(child, target.resolve(child.getFileName()));
                }
            }
        }
    }
}
