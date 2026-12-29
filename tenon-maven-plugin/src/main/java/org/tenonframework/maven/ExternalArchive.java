package org.tenonframework.maven;

import org.tenonframework.loader.TenonLauncher;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Builds an executable Tenon application jar that keeps all dependency jars in an external
 * {@code lib} directory next to the jar.
 *
 * <p>The jar embeds the launcher and application classes, declares
 * {@code Tenon-Layout: external} and {@code Tenon-Lib}, and writes the dependency names to
 * {@code BOOT-INF/classpath.idx}. The build is deterministic: entries are sorted and use a
 * fixed timestamp.</p>
 *
 * @author Tang
 */
public final class ExternalArchive {

    /** Name of the optional generated Dockerfile. */
    public static final String DOCKERFILE = "Dockerfile";

    private ExternalArchive() {
    }

    /**
     * Validates and normalizes the external library directory name.
     * @param libDirectory relative directory name
     * @return the normalized name using {@code /} separators
     */
    public static String normalizeLibDirectory(String libDirectory) {
        if (libDirectory == null || libDirectory.isBlank()) {
            throw new IllegalArgumentException("libDirectory must not be blank");
        }
        String value = libDirectory.trim().replace('\\', '/');
        Path path = Path.of(value);
        if (path.isAbsolute()) {
            throw new IllegalArgumentException("libDirectory must be relative: " + libDirectory);
        }
        for (Path part : path) {
            if ("..".equals(part.toString())) {
                throw new IllegalArgumentException(
                        "libDirectory must not contain '..': " + libDirectory);
            }
        }
        Path normalized = path.normalize();
        if (normalized.toString().isEmpty() || ".".equals(normalized.toString())) {
            throw new IllegalArgumentException("libDirectory must not be the output directory: "
                    + libDirectory);
        }
        return normalized.toString().replace('\\', '/');
    }

    /**
     * Creates the external-layout executable jar and copies all dependencies into the external
     * library directory. Any previous content of that library directory is removed first so
     * stale or duplicate jars are not loaded at runtime.
     * @param sourceJar the thin application jar produced by {@code maven-jar-plugin}
     * @param outputDirectory directory receiving the executable jar and library directory
     * @param baseName executable jar base name without {@code .jar}
     * @param loaderLocation the {@code tenon-loader} jar or classes directory
     * @param dependencies resolved runtime dependencies
     * @param mainClass application entry class
     * @param libDirectory external library directory name relative to the output directory
     * @return copied library jar file names in classpath order
     * @throws IOException if the jar or library directory cannot be written
     */
    public static List<String> repackage(Path sourceJar, Path outputDirectory, String baseName,
                                         Path loaderLocation, List<Dependency> dependencies,
                                         String mainClass, String libDirectory) throws IOException {
        if (mainClass == null || mainClass.isBlank()) {
            throw new IllegalArgumentException("mainClass must not be blank");
        }
        if (baseName == null || baseName.isBlank()) {
            throw new IllegalArgumentException("baseName must not be blank");
        }
        String libName = normalizeLibDirectory(libDirectory);
        Path outputRoot = outputDirectory.toAbsolutePath().normalize();
        Files.createDirectories(outputRoot);
        Path libDir = outputRoot.resolve(libName).normalize();
        if (!libDir.startsWith(outputRoot)) {
            throw new IOException("Library directory escapes the output directory: " + libName);
        }
        deleteRecursively(libDir);
        Files.createDirectories(libDir);

        List<Dependency> ordered = new ArrayList<>(dependencies);
        ordered.sort(Comparator.comparing((Dependency d) -> d.groupId() + ":" + d.artifactId()
                + ":" + d.version() + ":" + d.file().getFileName().toString()));
        Map<String, String> libNames = TenonArchive.resolveLibraryNames(ordered);
        List<String> copied = new ArrayList<>();
        for (Dependency dependency : ordered) {
            String name = libNames.get(TenonArchive.key(dependency));
            Files.copy(dependency.file(), libDir.resolve(name),
                    StandardCopyOption.REPLACE_EXISTING);
            copied.add(name);
        }

        Manifest manifest = new Manifest();
        Attributes attrs = manifest.getMainAttributes();
        attrs.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attrs.put(Attributes.Name.MAIN_CLASS, TenonLauncher.class.getName());
        attrs.putValue(TenonLauncher.START_CLASS, mainClass.trim());
        attrs.putValue(TenonLauncher.LAYOUT, TenonLauncher.LAYOUT_EXTERNAL);
        attrs.putValue(TenonLauncher.LIB_DIRECTORY, libName);
        attrs.putValue("Tenon-Classpath-Index", TenonArchive.CLASSPATH_INDEX);
        attrs.putValue("Created-By", "tenon-maven-plugin");

        Path target = outputRoot.resolve(baseName + ".jar");
        Path temp = Files.createTempFile(outputRoot, baseName + "-external-", ".jar");
        try {
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(temp))) {
                TenonArchive.writeManifest(out, manifest);
                TenonArchive.writeDirectory(out, "BOOT-INF/");
                TenonArchive.writeDirectory(out, TenonArchive.CLASSES_PREFIX);
                TenonArchive.writeDirectory(out, TenonArchive.LOADER_PREFIX);
                TenonArchive.writeLoader(out, loaderLocation);
                TenonArchive.writeApplication(out, sourceJar);
                StringBuilder classpath = new StringBuilder("# Tenon classpath index\n");
                for (String name : copied) {
                    classpath.append(name).append('\n');
                }
                TenonArchive.writeText(out, TenonArchive.CLASSPATH_INDEX, classpath.toString());
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.setPosixFilePermissions(target,
                        PosixFilePermissions.fromString("rw-r--r--"));
            } catch (UnsupportedOperationException ignored) {
                // Non-POSIX file systems keep the default permissions.
            }
        } finally {
            Files.deleteIfExists(temp);
        }
        return copied;
    }

    /**
     * Checks whether the given jar declares the external layout.
     * @param archive the jar to inspect
     * @return {@code true} when the manifest sets {@code Tenon-Layout: external}
     * @throws IOException if the jar cannot be read
     */
    public static boolean isExternal(Path archive) throws IOException {
        if (!Files.isRegularFile(archive)) {
            return false;
        }
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            ZipEntry entry = zip.getEntry("META-INF/MANIFEST.MF");
            if (entry == null) {
                return false;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                Manifest manifest = new Manifest(in);
                return TenonLauncher.LAYOUT_EXTERNAL.equalsIgnoreCase(
                        manifest.getMainAttributes().getValue(TenonLauncher.LAYOUT));
            }
        }
    }

    /**
     * Renders a Dockerfile that copies the library directory before the executable jar so
     * dependency changes do not invalidate the application layer.
     * @param baseImage base JRE image
     * @param jarName executable jar file name
     * @param libDirectory external library directory name
     * @param port exposed HTTP port
     * @return Dockerfile content
     */
    public static String renderDockerfile(String baseImage, String jarName, String libDirectory,
                                          int port) {
        String lib = normalizeLibDirectory(libDirectory);
        StringBuilder sb = new StringBuilder();
        sb.append("# Generated by tenon-maven-plugin (external layout). Build from this directory:\n");
        sb.append("#   docker build -t app:latest .\n");
        sb.append("FROM ").append(baseImage).append("\n");
        sb.append("WORKDIR /app\n");
        sb.append("COPY ").append(lib).append("/ /app/").append(lib).append("/\n");
        sb.append("COPY ").append(jarName).append(" /app/").append(jarName).append("\n");
        sb.append("EXPOSE ").append(port).append("\n");
        sb.append("ENTRYPOINT [\"java\", \"-jar\", \"/app/").append(jarName).append("\"]\n");
        return sb.toString();
    }

    private static void deleteRecursively(Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        if (!Files.isDirectory(path)) {
            Files.deleteIfExists(path);
            return;
        }
        List<Path> paths = new ArrayList<>();
        try (var stream = Files.walk(path)) {
            stream.forEach(paths::add);
        }
        for (int i = paths.size() - 1; i >= 0; i--) {
            Files.deleteIfExists(paths.get(i));
        }
    }
}
