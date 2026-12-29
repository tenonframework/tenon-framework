package org.tenonframework.maven;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Builds a deterministic, executable Tenon archive with nested dependency jars and layer indices.
 *
 * <p>Archive entries use a fixed timestamp and deterministic ordering so that identical inputs
 * always produce identical bytes, which is a prerequisite for Docker layer cache hits.</p>
 *
 * @author Tang
 */
public final class TenonArchive {

    /** Prefix of the embedded launcher classes. */
    public static final String LOADER_PREFIX = "org/tenonframework/loader/";

    /** Classes and resources of the application. */
    public static final String CLASSES_PREFIX = "BOOT-INF/classes/";

    /** Nested dependency jars. */
    public static final String LIB_PREFIX = "BOOT-INF/lib/";

    /** Ordered classpath index path. */
    public static final String CLASSPATH_INDEX = "BOOT-INF/classpath.idx";

    /** Docker layer index path. */
    public static final String LAYERS_INDEX = "BOOT-INF/layers.idx";

    private static final LocalDateTime FIXED_TIME = LocalDateTime.of(1980, 2, 1, 0, 0);

    private TenonArchive() {
    }

    /**
     * Checks whether the given jar has already been repackaged by this plugin.
     *
     * @param archive the jar to inspect
     * @return {@code true} when the jar carries the executable layout
     * @throws IOException if the jar cannot be read
     */
    public static boolean isExecutable(Path archive) throws IOException {
        if (!Files.isRegularFile(archive)) {
            return false;
        }
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.startsWith(CLASSES_PREFIX) || name.startsWith(LIB_PREFIX)) {
                    return true;
                }
            }
            ZipEntry manifestEntry = zip.getEntry("META-INF/MANIFEST.MF");
            if (manifestEntry == null) {
                return false;
            }
            try (InputStream in = zip.getInputStream(manifestEntry)) {
                Manifest manifest = new Manifest(in);
                return manifest.getMainAttributes().getValue("Start-Class") != null;
            }
        }
    }

    /**
     * Repackages the given thin jar into an executable layered archive.
     * @param sourceJar the thin jar produced by {@code maven-jar-plugin}
     * @param targetJar the destination executable jar
     * @param loaderLocation the {@code tenon-loader} jar or classes directory
     * @param dependencies resolved runtime dependencies
     * @param mainClass the application entry class
     * @throws IOException if the archive cannot be written
     */
    public static void repackage(Path sourceJar, Path targetJar, Path loaderLocation,
                                 List<Dependency> dependencies, String mainClass) throws IOException {
        if (mainClass == null || mainClass.isBlank()) {
            throw new IllegalArgumentException("mainClass must not be blank");
        }
        Path parent = targetJar.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        List<Dependency> ordered = new ArrayList<>(dependencies);
        ordered.sort(Comparator.comparing((Dependency d) -> d.groupId() + ":" + d.artifactId()
                + ":" + d.version() + ":" + d.file().getFileName().toString()));
        Map<String, String> libNames = resolveLibraryNames(ordered);

        Manifest manifest = new Manifest();
        Attributes attrs = manifest.getMainAttributes();
        attrs.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attrs.put(Attributes.Name.MAIN_CLASS, "org.tenonframework.loader.TenonLauncher");
        attrs.putValue("Start-Class", mainClass);
        attrs.putValue("Tenon-Classpath-Index", CLASSPATH_INDEX);
        attrs.putValue("Tenon-Layers-Index", LAYERS_INDEX);
        attrs.putValue("Created-By", "tenon-maven-plugin");

        Map<String, List<String>> layers = new LinkedHashMap<>();
        for (String layer : LayerRules.DEFAULT_ORDER) {
            layers.put(layer, new ArrayList<>());
        }
        layers.get(LayerRules.LOADER).add("META-INF/MANIFEST.MF");
        layers.get(LayerRules.LOADER).add(CLASSPATH_INDEX);
        layers.get(LayerRules.LOADER).add(LAYERS_INDEX);
        layers.get(LayerRules.LOADER).add(LOADER_PREFIX);
        layers.get(LayerRules.APPLICATION).add(CLASSES_PREFIX);

        Path temp = Files.createTempFile(parent, "tenon-repackage-", ".jar");
        try {
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(temp))) {
                writeManifest(out, manifest);
                writeDirectory(out, "BOOT-INF/");
                writeDirectory(out, CLASSES_PREFIX);
                writeDirectory(out, LIB_PREFIX);
                writeDirectory(out, LOADER_PREFIX);
                writeLoader(out, loaderLocation);
                writeApplication(out, sourceJar);
                for (Dependency dependency : ordered) {
                    String libPath = LIB_PREFIX + libNames.get(key(dependency));
                    writeNestedJar(out, libPath, dependency.file());
                    layers.get(LayerRules.layerOf(dependency)).add(libPath);
                }
                StringBuilder classpath = new StringBuilder("# Tenon classpath index\n");
                for (Dependency dependency : ordered) {
                    classpath.append(libNames.get(key(dependency))).append('\n');
                }
                writeText(out, CLASSPATH_INDEX, classpath.toString());
                writeText(out, LAYERS_INDEX, renderLayersIndex(layers));
            }
            Files.move(temp, targetJar, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Resolves the application main class from an explicit value, the source manifest or by
     * scanning application classes for a public static {@code main(String[])} method.
     * @param explicitMainClass configured main class, may be {@code null}
     * @param sourceJar the thin jar
     * @param dependencies resolved runtime dependencies
     * @return the resolved main class name
     * @throws IOException if the jar cannot be inspected
     */
    public static String resolveMainClass(String explicitMainClass, Path sourceJar,
                                          List<Dependency> dependencies) throws IOException {
        if (explicitMainClass != null && !explicitMainClass.isBlank()) {
            return explicitMainClass.trim();
        }
        try (JarFile jar = new JarFile(sourceJar.toFile())) {
            Manifest manifest = jar.getManifest();
            if (manifest != null) {
                String value = manifest.getMainAttributes().getValue(Attributes.Name.MAIN_CLASS);
                if (value != null && !value.isBlank()
                        && !value.startsWith("org.tenonframework.loader.")) {
                    return value.trim();
                }
            }
        }
        List<URL> urls = new ArrayList<>();
        urls.add(sourceJar.toUri().toURL());
        for (Dependency dependency : dependencies) {
            urls.add(dependency.file().toUri().toURL());
        }
        List<String> candidates = new ArrayList<>();
        try (java.net.URLClassLoader loader = new java.net.URLClassLoader(
                urls.toArray(new java.net.URL[0]), ClassLoader.getPlatformClassLoader())) {
            try (JarFile jar = new JarFile(sourceJar.toFile())) {
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (!name.endsWith(".class") || name.startsWith("META-INF/")
                            || name.equals("module-info.class")) {
                        continue;
                    }
                    String className = name.substring(0, name.length() - 6).replace('/', '.');
                    try {
                        Class<?> clazz = Class.forName(className, false, loader);
                        if (clazz.getDeclaredMethod("main", String[].class) != null
                                && java.lang.reflect.Modifier.isPublic(
                                        clazz.getDeclaredMethod("main", String[].class).getModifiers())
                                && java.lang.reflect.Modifier.isStatic(
                                        clazz.getDeclaredMethod("main", String[].class).getModifiers())) {
                            candidates.add(className);
                        }
                    } catch (Throwable ignored) {
                        // Ignore classes with missing optional dependencies or failing linkage.
                    }
                }
            }
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }
        throw new IllegalStateException(candidates.isEmpty()
                ? "No main class found; configure <mainClass> in tenon-maven-plugin"
                : "Multiple main classes found " + candidates
                        + "; configure <mainClass> in tenon-maven-plugin");
    }

    /**
     * Renders the layer index in the YAML list format understood by the loader tools mode.
     * @param layers layer names mapped to entry paths
     * @return the index content
     */
    public static String renderLayersIndex(Map<String, List<String>> layers) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<String>> layer : layers.entrySet()) {
            sb.append("- \"").append(layer.getKey()).append("\":\n");
            for (String path : layer.getValue()) {
                sb.append("  - \"").append(path).append("\"\n");
            }
        }
        return sb.toString();
    }

    private static String key(Dependency dependency) {
        return dependency.groupId() + ":" + dependency.artifactId() + ":" + dependency.version();
    }

    private static Map<String, String> resolveLibraryNames(List<Dependency> dependencies) {
        Map<String, String> names = new HashMap<>();
        Set<String> used = new HashSet<>();
        for (Dependency dependency : dependencies) {
            String base = dependency.file().getFileName().toString();
            String name = base;
            if (!used.add(name)) {
                name = dependency.groupId() + "-" + dependency.artifactId() + "-"
                        + dependency.version() + ".jar";
                if (!used.add(name)) {
                    throw new IllegalStateException("Duplicate library name: " + name);
                }
            }
            names.put(key(dependency), name);
        }
        return names;
    }

    private static void writeManifest(ZipOutputStream out, Manifest manifest) throws IOException {
        ZipEntry entry = new ZipEntry("META-INF/MANIFEST.MF");
        applyFixedTime(entry);
        out.putNextEntry(entry);
        manifest.write(out);
        out.closeEntry();
    }

    private static void writeDirectory(ZipOutputStream out, String name) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        applyFixedTime(entry);
        out.putNextEntry(entry);
        out.closeEntry();
    }

    private static void writeLoader(ZipOutputStream out, Path location) throws IOException {
        if (Files.isDirectory(location)) {
            List<Path> files = new ArrayList<>();
            try (var stream = Files.walk(location)) {
                stream.filter(Files::isRegularFile).forEach(files::add);
            }
            files.sort(Comparator.comparing(p -> location.relativize(p).toString()));
            for (Path file : files) {
                String name = location.relativize(file).toString().replace('\\', '/');
                writeBytes(out, new ZipEntry(name), Files.readAllBytes(file), false);
            }
            return;
        }
        try (ZipFile zip = new ZipFile(location.toFile())) {
            List<ZipEntry> entries = new ArrayList<>();
            Enumeration<? extends ZipEntry> all = zip.entries();
            while (all.hasMoreElements()) {
                entries.add(all.nextElement());
            }
            entries.sort(Comparator.comparing(ZipEntry::getName));
            for (ZipEntry entry : entries) {
                if (entry.isDirectory()) {
                    continue;
                }
                if (entry.getName().equals("META-INF/MANIFEST.MF")) {
                    continue;
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    writeBytes(out, new ZipEntry(entry.getName()), in.readAllBytes(), false);
                }
            }
        }
    }

    private static void writeApplication(ZipOutputStream out, Path sourceJar) throws IOException {
        try (ZipFile zip = new ZipFile(sourceJar.toFile())) {
            List<ZipEntry> entries = new ArrayList<>();
            Enumeration<? extends ZipEntry> all = zip.entries();
            while (all.hasMoreElements()) {
                entries.add(all.nextElement());
            }
            entries.sort(Comparator.comparing(ZipEntry::getName));
            for (ZipEntry entry : entries) {
                String name = entry.getName();
                if (entry.isDirectory() || name.equals("META-INF/MANIFEST.MF")
                        || name.equals("module-info.class") || isSignature(name)) {
                    continue;
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    writeBytes(out, new ZipEntry(CLASSES_PREFIX + name),
                            in.readAllBytes(), false);
                }
            }
        }
    }

    private static boolean isSignature(String name) {
        return name.startsWith("META-INF/") && (name.endsWith(".SF")
                || name.endsWith(".DSA") || name.endsWith(".RSA") || name.endsWith(".EC"));
    }

    private static void writeNestedJar(ZipOutputStream out, String name, Path file)
            throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        ZipEntry entry = new ZipEntry(name);
        applyFixedTime(entry);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(bytes.length);
        entry.setCompressedSize(bytes.length);
        CRC32 crc = new CRC32();
        crc.update(bytes);
        entry.setCrc(crc.getValue());
        out.putNextEntry(entry);
        out.write(bytes);
        out.closeEntry();
    }

    private static void writeText(ZipOutputStream out, String name, String content)
            throws IOException {
        writeBytes(out, new ZipEntry(name), content.getBytes(StandardCharsets.UTF_8), false);
    }

    private static void writeBytes(ZipOutputStream out, ZipEntry entry, byte[] bytes,
                                   boolean stored) throws IOException {
        applyFixedTime(entry);
        if (stored) {
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(bytes.length);
            entry.setCompressedSize(bytes.length);
            CRC32 crc = new CRC32();
            crc.update(bytes);
            entry.setCrc(crc.getValue());
        } else {
            entry.setMethod(ZipEntry.DEFLATED);
        }
        out.putNextEntry(entry);
        out.write(bytes);
        out.closeEntry();
    }

    private static void applyFixedTime(ZipEntry entry) {
        entry.setTimeLocal(FIXED_TIME);
    }
}
