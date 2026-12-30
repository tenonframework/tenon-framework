package org.tenonframework.loader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Extracts {@code BOOT-INF/classes} and {@code BOOT-INF/lib} from a Tenon executable jar into a
 * local cache directory so that a standard {@link TenonClassLoader} can load them.
 *
 * <p>Extraction is keyed by the archive path, size and last modified time. Concurrent launches
 * extract into a temporary sibling directory and move it atomically into place. Setting
 * {@code -Dtenon.loader.cache=off} forces a fresh temporary directory that is removed on exit.</p>
 *
 * @author Tang
 */
public final class NestedJarExtractor {

    /** Prefix of application classes and resources inside the executable jar. */
    public static final String CLASSES_PREFIX = "BOOT-INF/classes/";

    /** Prefix of nested dependency jars inside the executable jar. */
    public static final String LIB_PREFIX = "BOOT-INF/lib/";

    private static final String READY_MARKER = ".ready";

    private NestedJarExtractor() {
    }

    /**
     * Extracts the classpath entries of the given executable jar.
     * @param archive the executable jar
     * @return the directory containing {@code classes} and {@code lib}
     * @throws IOException if extraction fails
     */
    public static Path extract(Path archive) throws IOException {
        Path cacheRoot = cacheRoot();
        String key = key(archive);
        Path target = cacheRoot.resolve(key);
        if (Files.isRegularFile(target.resolve(READY_MARKER))) {
            return target;
        }
        Files.createDirectories(cacheRoot);
        Path staging = Files.createTempDirectory(cacheRoot, "extract-");
        try {
            extractInto(archive, staging);
            Files.writeString(staging.resolve(READY_MARKER), key);
            try {
                Files.move(staging, target);
                return target;
            } catch (java.nio.file.FileAlreadyExistsException e) {
                // Another process won the race; its completed directory is equivalent.
                deleteRecursively(staging);
                return target;
            }
        } catch (IOException | RuntimeException e) {
            deleteRecursively(staging);
            throw e;
        }
    }

    /**
     * Extracts the classpath entries of the given executable jar into an explicit directory.
     * @param archive the executable jar
     * @param destination the target directory
     * @throws IOException if extraction fails
     */
    public static void extractInto(Path archive, Path destination) throws IOException {
        Path classesDir = destination.resolve("classes");
        Path libDir = destination.resolve("lib");
        Files.createDirectories(classesDir);
        Files.createDirectories(libDir);
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if (name.startsWith("/") || name.contains("\\") || name.indexOf('\0') >= 0) {
                    throw new IOException("Illegal archive entry: " + name);
                }
                if (name.startsWith(CLASSES_PREFIX)) {
                    copyEntry(zip, entry, name.substring(CLASSES_PREFIX.length()), classesDir);
                } else if (name.startsWith(LIB_PREFIX) && name.endsWith(".jar")) {
                    copyEntry(zip, entry, name.substring(LIB_PREFIX.length()), libDir);
                }
            }
        }
    }

    private static void copyEntry(ZipFile zip, ZipEntry entry, String relative, Path baseDir)
            throws IOException {
        if (relative.startsWith("/") || relative.contains("\\")) {
            throw new IOException("Illegal archive entry: " + entry.getName());
        }
        Path base = baseDir.normalize();
        Path target = base.resolve(relative).normalize();
        if (!target.startsWith(base) || target.equals(base)) {
            throw new IOException("Illegal archive entry: " + entry.getName());
        }
        Files.createDirectories(target.getParent());
        try (InputStream in = zip.getInputStream(entry)) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Path cacheRoot() throws IOException {
        String cacheOff = System.getProperty(TenonLauncher.CACHE_OFF_PROPERTY);
        if ("off".equalsIgnoreCase(cacheOff) || "false".equalsIgnoreCase(cacheOff)) {
            Path temp = Files.createTempDirectory("tenon-loader-");
            temp.toFile().deleteOnExit();
            return temp;
        }
        String configured = System.getProperty(TenonLauncher.EXTRACT_DIR_PROPERTY);
        Path base = configured == null || configured.isEmpty()
                ? Path.of(System.getProperty("java.io.tmpdir"), "tenon-loader")
                : Path.of(configured);
        Files.createDirectories(base);
        return base;
    }

    private static String key(Path archive) throws IOException {
        String input = archive.toAbsolutePath().normalize() + "|"
                + Files.size(archive) + "|" + Files.getLastModifiedTime(archive).toMillis();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xf, 16));
                sb.append(Character.forDigit(b & 0xf, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static void deleteRecursively(Path path) {
        if (!Files.exists(path)) {
            return;
        }
        List<Path> paths = new ArrayList<>();
        try (var stream = Files.walk(path)) {
            stream.forEach(paths::add);
        } catch (IOException ignored) {
            return;
        }
        for (int i = paths.size() - 1; i >= 0; i--) {
            try {
                Files.deleteIfExists(paths.get(i));
            } catch (IOException ignored) {
                // Best-effort cleanup of staging files.
            }
        }
    }
}
