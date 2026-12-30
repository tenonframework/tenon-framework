package org.tenonframework.loader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for archive entry path validation.
 *
 * @author Tang
 */
class NestedJarExtractorTest {

    @TempDir
    Path temp;

    @Test
    void rejectsClassesEntryEscapingClassesDirectory() throws IOException {
        Path archive = archive("BOOT-INF/classes/../../escaped.txt");
        Path destination = temp.resolve("out");

        assertThrows(IOException.class, () -> NestedJarExtractor.extractInto(archive, destination));
        assertTrue(Files.notExists(temp.resolve("escaped.txt")),
                "archive entry must not be extracted outside its base directory");
    }

    @Test
    void rejectsAbsoluteAndBackslashEntryNames() throws IOException {
        Path absolute = archive("/BOOT-INF/classes/evil.txt");
        assertThrows(IOException.class,
                () -> NestedJarExtractor.extractInto(absolute, temp.resolve("out1")));

        Path backslash = archive("BOOT-INF/classes/..\\evil.txt");
        assertThrows(IOException.class,
                () -> NestedJarExtractor.extractInto(backslash, temp.resolve("out2")));
    }

    @Test
    void extractsValidEntries() throws IOException {
        Path archive = temp.resolve("valid.jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("BOOT-INF/classes/app/Hello.class"));
            zip.write("class".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("BOOT-INF/lib/dep.jar"));
            zip.write("jar".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        Path destination = temp.resolve("out");
        NestedJarExtractor.extractInto(archive, destination);

        assertEquals("class", Files.readString(destination.resolve("classes/app/Hello.class")));
        assertEquals("jar", Files.readString(destination.resolve("lib/dep.jar")));
    }

    private Path archive(String entryName) throws IOException {
        Path archive = temp.resolve("malicious.jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry(entryName));
            zip.write("payload".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return archive;
    }
}
