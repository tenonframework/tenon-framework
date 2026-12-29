package org.tenonframework.maven;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the external-layout archive builder.
 */
class ExternalArchiveTest {

    @TempDir
    Path temp;

    @Test
    void createsDeterministicExternalLayoutAndCleansStaleLibraries() throws Exception {
        Path loader = createJar("tenon-loader.jar", Map.of(
                "org/tenonframework/loader/TenonLauncher.class", "launcher"));
        Path thin = createJar("app.jar", Map.of(
                "com/example/Main.class", "main",
                "config.yml", "app:\n  name: demo\n  port: 8086\n"));
        List<Dependency> dependencies = List.of(
                new Dependency("com.google.inject", "guice", "7.0.0",
                        createJar("guice-7.0.0.jar", Map.of("com/google/inject/Inject.class", "inject"))),
                new Dependency("org.tenonframework", "tenon-app", "1.0.0",
                        createJar("tenon-app-1.0.0.jar", Map.of("org/tenonframework/app/App.class", "app"))));

        Path output = temp.resolve("tenon-external");
        Path lib = output.resolve("lib");
        Files.createDirectories(lib);
        Files.writeString(lib.resolve("stale.jar"), "stale");

        List<String> firstLibs = ExternalArchive.repackage(thin, output, "demo-app", loader,
                dependencies, "com.example.Main", "lib");
        assertEquals(List.of("guice-7.0.0.jar", "tenon-app-1.0.0.jar"), firstLibs);
        assertFalse(Files.exists(lib.resolve("stale.jar")));
        assertTrue(Files.isRegularFile(lib.resolve("guice-7.0.0.jar")));
        assertTrue(Files.isRegularFile(lib.resolve("tenon-app-1.0.0.jar")));

        Path jar = output.resolve("demo-app.jar");
        byte[] firstBytes = Files.readAllBytes(jar);
        assertTrue(ExternalArchive.isExternal(jar));
        assertFalse(ExternalArchive.isExternal(thin));
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            Manifest manifest = new Manifest(zip.getInputStream(
                    zip.getEntry("META-INF/MANIFEST.MF")));
            assertEquals("org.tenonframework.loader.TenonLauncher",
                    manifest.getMainAttributes().getValue(Attributes.Name.MAIN_CLASS));
            assertEquals("com.example.Main", manifest.getMainAttributes().getValue("Start-Class"));
            assertEquals("external", manifest.getMainAttributes().getValue("Tenon-Layout"));
            assertEquals("lib", manifest.getMainAttributes().getValue("Tenon-Lib"));
            assertTrue(zip.getEntry("BOOT-INF/classes/com/example/Main.class") != null);
            assertTrue(zip.getEntry("BOOT-INF/classes/config.yml") != null);
            assertTrue(zip.getEntry("org/tenonframework/loader/TenonLauncher.class") != null);
            assertTrue(zip.getEntry("BOOT-INF/lib/guice-7.0.0.jar") == null);
            String classpath = new String(zip.getInputStream(
                    zip.getEntry(TenonArchive.CLASSPATH_INDEX)).readAllBytes(),
                    StandardCharsets.UTF_8);
            assertTrue(classpath.contains("guice-7.0.0.jar"));
            assertTrue(classpath.contains("tenon-app-1.0.0.jar"));
        }

        Files.writeString(lib.resolve("stale-again.jar"), "stale");
        ExternalArchive.repackage(thin, output, "demo-app", loader, dependencies,
                "com.example.Main", "lib");
        assertFalse(Files.exists(lib.resolve("stale-again.jar")));
        assertArrayEquals(firstBytes, Files.readAllBytes(jar));

        String dockerfile = ExternalArchive.renderDockerfile(
                "eclipse-temurin:25-jre", "demo-app.jar", "lib", 8086);
        assertTrue(dockerfile.contains("FROM eclipse-temurin:25-jre"));
        assertTrue(dockerfile.contains("COPY lib/ /app/lib/"));
        assertTrue(dockerfile.contains("COPY demo-app.jar /app/demo-app.jar"));
        assertTrue(dockerfile.contains("EXPOSE 8086"));
        assertTrue(dockerfile.contains("ENTRYPOINT [\"java\", \"-jar\", \"/app/demo-app.jar\"]"));
    }

    @Test
    void normalizesAndValidatesLibraryDirectory() {
        assertEquals("lib", ExternalArchive.normalizeLibDirectory(" lib "));
        assertEquals("deps/lib", ExternalArchive.normalizeLibDirectory("deps\\lib"));
        assertThrows(IllegalArgumentException.class,
                () -> ExternalArchive.normalizeLibDirectory(" "));
        assertThrows(IllegalArgumentException.class,
                () -> ExternalArchive.normalizeLibDirectory("/lib"));
        assertThrows(IllegalArgumentException.class,
                () -> ExternalArchive.normalizeLibDirectory("../lib"));
        assertThrows(IllegalArgumentException.class,
                () -> ExternalArchive.normalizeLibDirectory("."));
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
