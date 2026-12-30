package org.tenonframework.maven;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for layer path validation and Dockerfile rendering.
 *
 * @author Tang
 */
class LayerLayoutTest {

    @TempDir
    Path temp;

    @Test
    void renderDockerfileRejectsInjectionsAndInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> LayerLayout.renderDockerfile(
                List.of("../escape"), "eclipse-temurin:21-jre", 8080));
        assertThrows(IllegalArgumentException.class, () -> LayerLayout.renderDockerfile(
                List.of("application"), "base\nRUN touch /tmp/pwned", 8080));
        assertThrows(IllegalArgumentException.class, () -> LayerLayout.renderDockerfile(
                List.of("application"), "", 8080));
        assertThrows(IllegalArgumentException.class, () -> LayerLayout.renderDockerfile(
                List.of("application"), "eclipse-temurin:21-jre", 0));
        assertThrows(IllegalArgumentException.class, () -> LayerLayout.renderDockerfile(
                List.of("application"), "eclipse-temurin:21-jre", 70000));
    }

    @Test
    void generateRejectsMaliciousLayerNameWithoutWipingUnrelatedFiles() throws IOException {
        Path archive = archive("- \"../escape\":\n- \"BOOT-INF/classes/\"\n",
                "BOOT-INF/classes/app.properties");
        Path output = temp.resolve("out");
        Files.createDirectories(output);
        Files.writeString(output.resolve("keep.txt"), "user data");

        assertThrows(IllegalArgumentException.class,
                () -> LayerLayout.generate(archive, output, "eclipse-temurin:21-jre", 8080));
        assertEquals("user data", Files.readString(output.resolve("keep.txt")));
        assertTrue(Files.notExists(temp.resolve("escape")));
    }

    @Test
    void generateRejectsEntriesEscapingLayerDirectory() throws IOException {
        Path archive = archive("- \"application\":\n- \"../escape.txt\"\n",
                "../escape.txt");
        Path output = temp.resolve("out");
        Files.createDirectories(output);
        Files.writeString(output.resolve("keep.txt"), "user data");

        assertThrows(IOException.class,
                () -> LayerLayout.generate(archive, output, "eclipse-temurin:21-jre", 8080));
        assertEquals("user data", Files.readString(output.resolve("keep.txt")));
    }

    @Test
    void generatePreservesUnrelatedFilesAndRendersValidDockerfile() throws IOException {
        Path archive = archive("- \"application\":\n- \"BOOT-INF/classes/\"\n",
                "BOOT-INF/classes/app.properties");
        Path output = temp.resolve("out");
        Files.createDirectories(output);
        Files.writeString(output.resolve("keep.txt"), "user data");

        List<String> layers = LayerLayout.generate(archive, output, "eclipse-temurin:21-jre", 9090);
        assertEquals(List.of("application"), layers);
        assertEquals("user data", Files.readString(output.resolve("keep.txt")));
        String dockerfile = Files.readString(output.resolve(LayerLayout.DOCKERFILE));
        assertTrue(dockerfile.contains("COPY application/ ./"));
        assertTrue(dockerfile.contains("EXPOSE 9090"));
    }

    private Path archive(String index, String entry) throws IOException {
        Path archive = temp.resolve("app.jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("BOOT-INF/layers.idx"));
            zip.write(index.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry(entry));
            zip.write("payload".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return archive;
    }
}
