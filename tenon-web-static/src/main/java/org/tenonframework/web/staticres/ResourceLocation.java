package org.tenonframework.web.staticres;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;

/**
 * A single static resource root resolved from a configured location string.
 *
 * <p>Supported forms:</p>
 * <ul>
 *   <li>{@code classpath:/static/**} — resources on the classpath under {@code /static/}</li>
 *   <li>{@code file:./dist/**} — files under {@code ./dist/} relative to the directory containing
 *   the running application jar</li>
 *   <li>{@code file:/abs/path/**} — files under an absolute directory</li>
 * </ul>
 *
 * @author Tang
 */
final class ResourceLocation {

    private static final String CLASSPATH = "classpath:";
    private static final String FILE = "file:";
    private static final String RECURSIVE = "/**";

    private final String kind;
    private final String prefix;
    private final String description;

    private ResourceLocation(String kind, String prefix, String description) {
        this.kind = kind;
        this.prefix = prefix;
        this.description = description;
    }

    /**
     * Parses a configured location into a resource root.
     * @param location the location string
     * @param appDirectory the directory containing the running application, used for {@code ./}
     * @return the resolved location
     */
    static ResourceLocation parse(String location, Path appDirectory) {
        String value = location == null ? "" : location.trim();
        if (value.startsWith(CLASSPATH)) {
            String path = normalizeRoot(value.substring(CLASSPATH.length()));
            return new ResourceLocation(CLASSPATH, path, location);
        }
        if (value.startsWith(FILE)) {
            String raw = value.substring(FILE.length());
            String path = stripRecursive(raw);
            Path base;
            if (path.startsWith("/")) {
                base = Paths.get(path);
            } else {
                String relative = path.startsWith("./") ? path.substring(2) : path;
                base = appDirectory.resolve(relative);
            }
            return new ResourceLocation(FILE, base.normalize().toString(), location);
        }
        // Bare path: treat as classpath for backward friendliness.
        String path = normalizeRoot(value);
        return new ResourceLocation(CLASSPATH, path, location);
    }

    /**
     * Opens a resource by its path relative to this root, or returns {@code null} when absent.
     * @param relativePath the normalized relative path, without a leading slash
     * @return the stream, or {@code null} when not found
     */
    InputStream open(String relativePath) {
        if (CLASSPATH.equals(kind)) {
            String resource = prefix.isEmpty() ? relativePath : prefix + "/" + relativePath;
            ClassLoader context = Thread.currentThread().getContextClassLoader();
            InputStream in = context != null ? context.getResourceAsStream(resource) : null;
            if (in == null) {
                in = ResourceLocation.class.getClassLoader().getResourceAsStream(resource);
            }
            return in;
        }
        Path base = Paths.get(prefix);
        Path target = base.resolve(relativePath).normalize();
        if (!target.startsWith(base)) {
            return null; // Path traversal guard.
        }
        if (!Files.isRegularFile(target)) {
            return null;
        }
        try {
            return Files.newInputStream(target);
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Returns a readable description of this location.
     * @return the description
     */
    String description() {
        return description;
    }

    /**
     * Resolves the directory containing the running application jar, so that {@code ./} in a
     * {@code file:} location means the directory next to the jar. In exploded/development mode
     * (code source is a classes directory or unavailable) the current working directory is used.
     * @return the application directory
     */
    static Path appDirectory() {
        try {
            CodeSource source = ResourceLocation.class.getProtectionDomain().getCodeSource();
            if (source != null && source.getLocation() != null) {
                URI uri = source.getLocation().toURI();
                File file = new File(uri);
                Path path = file.toPath().toAbsolutePath().normalize();
                if (path.getFileName() != null
                        && path.getFileName().toString().toLowerCase().endsWith(".jar")) {
                    Path parent = path.getParent();
                    if (parent != null) {
                        return parent;
                    }
                }
            }
        } catch (Exception ignored) {
            // Fall through to the working directory.
        }
        return Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
    }

    private static String normalizeRoot(String raw) {
        String value = stripRecursive(raw);
        while (value.startsWith("/")) {
            value = value.substring(1);
        }
        return value;
    }

    private static String stripRecursive(String raw) {
        String value = raw.trim();
        if (value.endsWith(RECURSIVE)) {
            value = value.substring(0, value.length() - RECURSIVE.length());
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }
}
