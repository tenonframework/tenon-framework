package org.tenonframework.plugin;

import org.tenonframework.plugin.fixture.GreeterApi;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;

/**
 * Compiles plugin fixtures with the JDK compiler and packages them into jar files at test time.
 *
 * @author Tang
 */
final class PluginFixtureBuilder {

    private PluginFixtureBuilder() {
    }

    static Path buildJar(Path dir, String jarName, Map<String, String> sources,
                         Map<String, String> manifestAttributes, List<String> providers)
            throws IOException {
        Path root = Files.createDirectories(dir.resolve(jarName.replace(".jar", "") + "-work"));
        Path src = Files.createDirectories(root.resolve("src"));
        Path classes = Files.createDirectories(root.resolve("classes"));
        List<String> sourcePaths = new ArrayList<>();
        for (Map.Entry<String, String> entry : sources.entrySet()) {
            Path file = src.resolve(entry.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, entry.getValue(), StandardCharsets.UTF_8);
            sourcePaths.add(file.toString());
        }
        if (!sourcePaths.isEmpty()) {
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) {
                throw new IllegalStateException("JDK compiler is required to build test plugins");
            }
            List<String> args = new ArrayList<>();
            args.add("-classpath");
            args.add(compileClasspath());
            args.add("-d");
            args.add(classes.toString());
            args.addAll(sourcePaths);
            java.io.ByteArrayOutputStream errors = new java.io.ByteArrayOutputStream();
            int code = compiler.run(null, null, errors, args.toArray(new String[0]));
            if (code != 0) {
                throw new IllegalStateException("Plugin fixture compilation failed:\n"
                        + errors.toString(StandardCharsets.UTF_8));
            }
        }
        if (providers != null && !providers.isEmpty()) {
            Path services = classes.resolve("META-INF/services/" + TenonPlugin.class.getName());
            Files.createDirectories(services.getParent());
            Files.writeString(services, String.join("\n", providers) + "\n", StandardCharsets.UTF_8);
        }
        Path jar = dir.resolve(jarName);
        Manifest manifest = new Manifest();
        Attributes attributes = manifest.getMainAttributes();
        attributes.putValue("Manifest-Version", "1.0");
        if (manifestAttributes != null) {
            manifestAttributes.forEach(attributes::putValue);
        }
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar), manifest);
             Stream<Path> walk = Files.walk(classes)) {
            List<Path> files = walk.filter(Files::isRegularFile).sorted().toList();
            for (Path file : files) {
                String name = classes.relativize(file).toString().replace('\\', '/');
                JarEntry entry = new JarEntry(name);
                entry.setTime(0L);
                out.putNextEntry(entry);
                out.write(Files.readAllBytes(file));
                out.closeEntry();
            }
        }
        return jar;
    }

    private static String compileClasspath() {
        Set<String> entries = new LinkedHashSet<>();
        addLocation(entries, PluginManager.class);
        addLocation(entries, GreeterApi.class);
        String classpath = System.getProperty("java.class.path");
        if (classpath != null) {
            for (String entry : classpath.split(File.pathSeparator)) {
                if (!entry.isBlank()) {
                    entries.add(entry);
                }
            }
        }
        return String.join(File.pathSeparator, entries);
    }

    private static void addLocation(Set<String> entries, Class<?> type) {
        try {
            URL location = type.getProtectionDomain().getCodeSource().getLocation();
            entries.add(Path.of(location.toURI()).toString());
        } catch (Exception ignored) {
            // System class path already contains the class location when this fails.
        }
    }
}
