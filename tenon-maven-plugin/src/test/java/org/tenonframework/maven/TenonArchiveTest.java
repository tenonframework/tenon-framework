package org.tenonframework.maven;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tenonframework.loader.LayerExtractor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for deterministic archive generation and Docker layer layout.
 */
class TenonArchiveTest {

    @TempDir
    Path temp;

    @Test
    void repackagesDeterministicallyAndGeneratesLayers() throws Exception {
        Path loader = createJar("tenon-loader.jar", Map.of(
                "org/tenonframework/loader/TenonLauncher.class", "launcher"));
        Path thin = createJar("app.jar", Map.of(
                "com/example/Main.class", "main",
                "config.yml", "app:\n  name: demo\n  port: 8086\n"));
        List<Dependency> dependencies = List.of(
                new Dependency("com.google.inject", "guice", "7.0.0",
                        createJar("guice-7.0.0.jar", Map.of("com/google/inject/Inject.class", "inject"))),
                new Dependency("org.tenonframework", "tenon-app", "1.0.0",
                        createJar("tenon-app-1.0.0.jar", Map.of("org/tenonframework/app/App.class", "app"))),
                new Dependency("com.example", "internal", "1.0.0-SNAPSHOT",
                        createJar("internal-1.0.0-SNAPSHOT.jar", Map.of("com/example/Internal.class", "i"))));

        Path first = temp.resolve("first.jar");
        Path second = temp.resolve("second.jar");
        TenonArchive.repackage(thin, first, loader, dependencies, "com.example.Main");
        TenonArchive.repackage(thin, second, loader, dependencies, "com.example.Main");
        assertArrayEquals(Files.readAllBytes(first), Files.readAllBytes(second));

        try (ZipFile zip = new ZipFile(first.toFile())) {
            Manifest manifest = new Manifest(zip.getInputStream(zip.getEntry("META-INF/MANIFEST.MF")));
            assertEquals("org.tenonframework.loader.TenonLauncher",
                    manifest.getMainAttributes().getValue(Attributes.Name.MAIN_CLASS));
            assertEquals("com.example.Main", manifest.getMainAttributes().getValue("Start-Class"));
            assertTrue(zip.getEntry("BOOT-INF/classes/com/example/Main.class") != null);
            assertTrue(zip.getEntry("BOOT-INF/classes/config.yml") != null);
            assertTrue(zip.getEntry("BOOT-INF/lib/guice-7.0.0.jar") != null);
            assertTrue(zip.getEntry("org/tenonframework/loader/TenonLauncher.class") != null);
            assertEquals(ZipEntry.STORED, zip.getEntry("BOOT-INF/lib/guice-7.0.0.jar").getMethod());
            String classpath = new String(zip.getInputStream(zip.getEntry(
                    TenonArchive.CLASSPATH_INDEX)).readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(classpath.contains("guice-7.0.0.jar"));
        }

        Map<String, List<String>> layers = LayerExtractor.readLayers(first);
        assertEquals(List.of("loader", "dependencies", "tenon-framework",
                "snapshot-dependencies", "application"), List.copyOf(layers.keySet()));
        assertEquals(List.of("BOOT-INF/lib/guice-7.0.0.jar"), layers.get("dependencies"));
        assertEquals(List.of("BOOT-INF/lib/tenon-app-1.0.0.jar"), layers.get("tenon-framework"));
        assertEquals(List.of("BOOT-INF/lib/internal-1.0.0-SNAPSHOT.jar"),
                layers.get("snapshot-dependencies"));

        Path output = temp.resolve("layers");
        List<String> generated = LayerLayout.generate(first, output, "eclipse-temurin:25-jre", 0);
        assertEquals(List.copyOf(layers.keySet()), generated);
        assertTrue(Files.isRegularFile(output.resolve("dependencies/BOOT-INF/lib/guice-7.0.0.jar")));
        assertTrue(Files.isRegularFile(output.resolve("application/BOOT-INF/classes/config.yml")));
        String dockerfile = Files.readString(output.resolve("Dockerfile"), StandardCharsets.UTF_8);
        assertTrue(dockerfile.contains("COPY dependencies/ ./"));
        assertTrue(dockerfile.contains("COPY application/ ./"));
        assertTrue(dockerfile.contains("EXPOSE 8086"));
        assertTrue(dockerfile.contains("org.tenonframework.loader.TenonLauncher"));
    }

    @Test
    void detectsExecutableArchives() throws Exception {
        Path loader = createJar("loader.jar", Map.of(
                "org/tenonframework/loader/TenonLauncher.class", "launcher"));
        Path thin = createJar("plain.jar", Map.of("com/example/Main.class", "main"));
        assertFalse(TenonArchive.isExecutable(thin));

        Path executable = temp.resolve("app.jar");
        TenonArchive.repackage(thin, executable, loader, List.of(), "com.example.Main");
        assertTrue(TenonArchive.isExecutable(executable));
    }

    private Path createJar(String name, Map<String, String> entries) throws IOException {
        Path jar = temp.resolve(name);
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar), manifest)) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                out.putNextEntry(new ZipEntry(entry.getKey()));
                out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return jar;
    }
}
