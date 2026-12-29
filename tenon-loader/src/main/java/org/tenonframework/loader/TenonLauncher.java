package org.tenonframework.loader;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

/**
 * Entry point of Tenon executable archives and exploded Docker layer directories.
 *
 * <p>The launcher reads {@code Start-Class} from the manifest, assembles a {@link TenonClassLoader}
 * over {@code BOOT-INF/classes} and {@code BOOT-INF/lib}, installs it as the thread context class
 * loader and invokes the application's {@code main} method. Setting
 * {@code -Dtenon.jarmode=tools} switches to layer inspection / extraction instead of launching
 * the application.</p>
 *
 * @author Tang
 */
public final class TenonLauncher {

    /** Manifest attribute holding the application entry class. */
    public static final String START_CLASS = "Start-Class";

    /** System property selecting tools mode. */
    public static final String JARMODE_PROPERTY = "tenon.jarmode";

    /** System property overriding the extraction cache root. */
    public static final String EXTRACT_DIR_PROPERTY = "tenon.loader.extract-dir";

    /** System property disabling the extraction cache ("off" or "false"). */
    public static final String CACHE_OFF_PROPERTY = "tenon.loader.cache";

    /** Manifest attribute declaring the packaging layout. */
    public static final String LAYOUT = "Tenon-Layout";

    /** Layout value for an executable jar with dependencies in an external directory. */
    public static final String LAYOUT_EXTERNAL = "external";

    /** Manifest attribute naming the external library directory. */
    public static final String LIB_DIRECTORY = "Tenon-Lib";

    /** System property overriding the external library directory. */
    public static final String LIB_PROPERTY = "tenon.lib";

    /** Environment variable overriding the external library directory. */
    public static final String LIB_ENV = "TENON_LIB";

    private static final String DEFAULT_LIB_DIRECTORY = "lib";
    private static final String CLASSPATH_INDEX = "BOOT-INF/classpath.idx";
    private static final String BOOT_CLASSES = "BOOT-INF/classes";
    private static final String BOOT_LIB = "BOOT-INF/lib";
    private static final String MANIFEST = "META-INF/MANIFEST.MF";

    private TenonLauncher() {
    }

    /**
     * Launcher main method.
     * @param args application arguments, forwarded to {@code Start-Class#main}
     * @throws Exception if the archive cannot be read or the entry class fails to start
     */
    public static void main(String[] args) throws Exception {
        Path root = locateRoot();
        if ("tools".equals(System.getProperty(JARMODE_PROPERTY))) {
            LayerExtractor.run(root, args);
            return;
        }
        launch(root, args == null ? new String[0] : args);
    }

    /**
     * Launches the application from the given executable jar or exploded directory.
     * @param root the executable jar or exploded directory
     * @param args arguments passed to the application main method
     * @throws Exception if startup fails
     */
    public static void launch(Path root, String[] args) throws Exception {
        Manifest manifest = readManifest(root);
        String startClass = manifest == null ? null
                : manifest.getMainAttributes().getValue(START_CLASS);
        if (startClass == null || startClass.isBlank()) {
            throw new IllegalStateException("Manifest attribute " + START_CLASS + " is missing in " + root);
        }
        boolean external = LAYOUT_EXTERNAL.equalsIgnoreCase(
                manifest.getMainAttributes().getValue(LAYOUT));
        List<String> libraries = readClasspathIndex(root);
        URL[] urls = external
                ? buildExternalClasspath(root, manifest, libraries)
                : buildClasspath(root, libraries);
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try (TenonClassLoader loader = new TenonClassLoader(urls)) {
            Thread.currentThread().setContextClassLoader(loader);
            Class<?> mainClass = Class.forName(startClass, true, loader);
            Method main = mainClass.getMethod("main", String[].class);
            if (!Modifier.isStatic(main.getModifiers())) {
                throw new IllegalStateException("Entry method is not static: " + startClass);
            }
            try {
                main.invoke(null, (Object) args);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof Exception exception) {
                    throw exception;
                }
                if (cause instanceof Error error) {
                    throw error;
                }
                throw e;
            }
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }

    /**
     * Resolves the archive or exploded directory that contains this launcher class.
     * @return the archive path or exploded root directory
     * @throws Exception if the code source cannot be resolved
     */
    public static Path locateRoot() throws Exception {
        URL location = TenonLauncher.class.getProtectionDomain().getCodeSource().getLocation();
        Path path = Path.of(location.toURI());
        if (Files.isDirectory(path)) {
            return Files.isDirectory(path.resolve(BOOT_CLASSES)) ? path : path.getParent();
        }
        return path;
    }

    private static Manifest readManifest(Path root) throws IOException {
        if (Files.isDirectory(root)) {
            Path file = root.resolve(MANIFEST);
            if (!Files.isRegularFile(file)) {
                return null;
            }
            try (InputStream in = Files.newInputStream(file)) {
                return new Manifest(in);
            }
        }
        try (ZipFile zip = new ZipFile(root.toFile())) {
            var entry = zip.getEntry(MANIFEST);
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                return new Manifest(in);
            }
        }
    }

    private static List<String> readClasspathIndex(Path root) throws IOException {
        List<String> entries = new ArrayList<>();
        if (Files.isDirectory(root)) {
            Path index = root.resolve(CLASSPATH_INDEX);
            if (Files.isRegularFile(index)) {
                for (String line : Files.readAllLines(index)) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                        entries.add(trimmed);
                    }
                }
            }
            return entries;
        }
        try (ZipFile zip = new ZipFile(root.toFile())) {
            var entry = zip.getEntry(CLASSPATH_INDEX);
            if (entry != null) {
                try (InputStream in = zip.getInputStream(entry)) {
                    for (String line : new String(in.readAllBytes(),
                            java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
                        String trimmed = line.trim();
                        if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                            entries.add(trimmed);
                        }
                    }
                }
            }
        }
        return entries;
    }

    /**
     * Adds a jar to the active Tenon class loader at runtime. Only classes and resources that
     * have not been loaded yet become visible; existing classes are never reloaded.
     * @param jar path to the jar file
     * @return {@code true} when the jar was added, {@code false} when it was already present
     * @throws IOException if the jar cannot be added
     */
    public static boolean loadLibrary(Path jar) throws IOException {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        if (context instanceof TenonClassLoader tenonClassLoader) {
            return tenonClassLoader.addLibrary(jar);
        }
        throw new IllegalStateException("Current thread context class loader is not a TenonClassLoader");
    }

    private static URL[] buildExternalClasspath(Path root, Manifest manifest,
                                                List<String> libraries) throws IOException {
        Path base;
        Path classesDir;
        if (Files.isDirectory(root)) {
            base = root.toAbsolutePath().normalize();
            classesDir = root.resolve(BOOT_CLASSES);
        } else {
            base = root.toAbsolutePath().normalize().getParent();
            if (base == null) {
                throw new IllegalStateException("Cannot resolve the directory of " + root);
            }
            classesDir = NestedJarExtractor.extract(root).resolve("classes");
        }
        Path libDirectory = resolveLibraryDirectory(base, manifest);
        if (!Files.isDirectory(libDirectory)) {
            throw new IllegalStateException("External library directory not found: " + libDirectory);
        }
        LinkedHashSet<Path> loaded = new LinkedHashSet<>();
        List<URL> urls = new ArrayList<>();
        urls.add(classesDir.toUri().toURL());
        for (String name : libraries) {
            Path jar = resolveLibraryJar(libDirectory, name);
            if (!Files.isRegularFile(jar)) {
                throw new IllegalStateException(
                        "Library listed in classpath index is missing: " + jar);
            }
            if (loaded.add(jar)) {
                urls.add(jar.toUri().toURL());
            }
        }
        try (Stream<Path> stream = Files.list(libDirectory)) {
            List<Path> extras = stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .map(p -> p.toAbsolutePath().normalize())
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
            for (Path jar : extras) {
                if (loaded.add(jar)) {
                    urls.add(jar.toUri().toURL());
                }
            }
        }
        return urls.toArray(new URL[0]);
    }

    private static Path resolveLibraryDirectory(Path base, Manifest manifest) {
        String override = System.getProperty(LIB_PROPERTY);
        if (override == null || override.isBlank()) {
            override = System.getenv(LIB_ENV);
        }
        if (override != null && !override.isBlank()) {
            return Path.of(override.trim()).toAbsolutePath().normalize();
        }
        String configured = manifest.getMainAttributes().getValue(LIB_DIRECTORY);
        String name = configured == null || configured.isBlank()
                ? DEFAULT_LIB_DIRECTORY
                : configured.trim();
        Path relative = Path.of(name);
        if (relative.isAbsolute()) {
            throw new IllegalStateException("Manifest attribute " + LIB_DIRECTORY
                    + " must be a relative directory: " + name);
        }
        Path root = base.toAbsolutePath().normalize();
        Path resolved = root.resolve(relative).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalStateException("Manifest attribute " + LIB_DIRECTORY
                    + " escapes the application directory: " + name);
        }
        return resolved;
    }

    private static Path resolveLibraryJar(Path libDirectory, String name) {
        Path root = libDirectory.toAbsolutePath().normalize();
        Path jar = root.resolve(name).normalize();
        if (!jar.startsWith(root)) {
            throw new IllegalStateException("Illegal library entry in classpath index: " + name);
        }
        return jar;
    }

    private static URL[] buildClasspath(Path root, List<String> libraries) throws IOException {
        Path classesDir;
        Path libDir;
        if (Files.isDirectory(root)) {
            classesDir = root.resolve(BOOT_CLASSES);
            libDir = root.resolve(BOOT_LIB);
        } else {
            Path extracted = NestedJarExtractor.extract(root);
            classesDir = extracted.resolve("classes");
            libDir = extracted.resolve("lib");
        }
        List<URL> urls = new ArrayList<>();
        urls.add(classesDir.toUri().toURL());
        if (Files.isDirectory(libDir)) {
            if (!libraries.isEmpty()) {
                for (String name : libraries) {
                    Path jar = libDir.resolve(name);
                    if (Files.isRegularFile(jar)) {
                        urls.add(jar.toUri().toURL());
                    }
                }
            } else {
                try (Stream<Path> stream = Files.list(libDir)) {
                    stream.filter(p -> p.getFileName().toString().endsWith(".jar"))
                            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                            .forEach(p -> {
                                try {
                                    urls.add(p.toUri().toURL());
                                } catch (IOException e) {
                                    throw new java.io.UncheckedIOException(e);
                                }
                            });
                }
            }
        }
        return urls.toArray(new URL[0]);
    }
}
