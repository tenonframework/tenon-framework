package com.example.mavenplugin.controller;

import com.example.mavenplugin.Main;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.QueryParam;
import org.tenonframework.loader.TenonLauncher;
import org.tenonframework.web.mark.Controller;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Exposes the packaging layout produced by {@code tenon-maven-plugin}.
 *
 * <p>The endpoints show which layout ({@code layered} or {@code external}) the running archive
 * uses, its manifest attributes, and where dependencies are loaded from. Run the packaged jar
 * (rather than {@link Main} directly from an IDE) to see meaningful values.</p>
 *
 * @author Tang
 */
@Controller
@jakarta.ws.rs.Path("/api")
public class BuildInfoController {

    private static final String START_CLASS = "Start-Class";
    private static final String LAYOUT = "Tenon-Layout";
    private static final String LAYOUT_EXTERNAL = "external";
    private static final String LIB_DIRECTORY = "Tenon-Lib";
    private static final String DEFAULT_LIB = "lib";
    private static final String MANIFEST_ENTRY = "META-INF/MANIFEST.MF";
    private static final String BOOT_LIB = "BOOT-INF/lib/";

    /**
     * Returns a greeting, useful for verifying that the packaged server responds.
     *
     * @param name optional name to greet
     * @return the greeting payload
     */
    @GET
    @jakarta.ws.rs.Path("/hello")
    public Object hello(@QueryParam("name") String name) {
        String target = name == null || name.isBlank() ? "Tenon" : name.trim();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Hello, " + target + "!");
        body.put("hint", "GET /api/build-info shows the packaging layout of this process");
        return body;
    }

    /**
     * Reports how the running application was packaged.
     *
     * @return manifest attributes, layout and loaded dependency names
     */
    @GET
    @jakarta.ws.rs.Path("/build-info")
    public Object buildInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        Path root;
        try {
            root = TenonLauncher.locateRoot();
        } catch (Exception e) {
            info.put("packaged", false);
            info.put("reason", "Cannot resolve archive location: " + e.getMessage());
            return info;
        }
        boolean exploded = Files.isDirectory(root);
        info.put("archive", root.toString());
        info.put("archiveType", exploded ? "exploded" : "jar");
        try {
            Attributes attributes = readManifest(root);
            String layout = attributes.getValue(LAYOUT);
            boolean external = LAYOUT_EXTERNAL.equalsIgnoreCase(layout);
            String libName = attributes.getValue(LIB_DIRECTORY);
            if (libName == null || libName.isBlank()) {
                libName = DEFAULT_LIB;
            }
            List<String> libraries = readLibraries(root, external, libName);
            info.put("packaged", attributes.getValue(START_CLASS) != null);
            info.put("layout", external ? LAYOUT_EXTERNAL : "layered");
            info.put("startClass", attributes.getValue(START_CLASS));
            info.put("mainClass", Main.class.getName());
            info.put("classLoader", Main.class.getClassLoader().getClass().getName());
            info.put("threadContextClassLoader",
                    Thread.currentThread().getContextClassLoader().getClass().getName());
            info.put("libraryDirectory", external ? libName : "BOOT-INF/lib");
            info.put("dependencyCount", libraries.size());
            info.put("dependencies", libraries);
        } catch (IOException | RuntimeException e) {
            info.put("error", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return info;
    }

    private static Attributes readManifest(Path root) throws IOException {
        if (Files.isDirectory(root)) {
            Path file = root.resolve(MANIFEST_ENTRY);
            if (!Files.isRegularFile(file)) {
                return new Attributes();
            }
            try (InputStream in = Files.newInputStream(file)) {
                return new Manifest(in).getMainAttributes();
            }
        }
        try (JarFile jar = new JarFile(root.toFile())) {
            Manifest manifest = jar.getManifest();
            return manifest == null ? new Attributes() : manifest.getMainAttributes();
        }
    }

    private static List<String> readLibraries(Path root, boolean external, String libName)
            throws IOException {
        if (external) {
            Path base = Files.isDirectory(root) ? root : root.toAbsolutePath().getParent();
            if (base == null) {
                return List.of();
            }
            return jarNames(base.resolve(libName));
        }
        if (Files.isDirectory(root)) {
            return jarNames(root.resolve("BOOT-INF").resolve("lib"));
        }
        List<String> names = new ArrayList<>();
        try (ZipFile zip = new ZipFile(root.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith(BOOT_LIB) && name.endsWith(".jar")) {
                    names.add(name.substring(BOOT_LIB.length()));
                }
            }
        }
        names.sort(Comparator.naturalOrder());
        return names;
    }

    private static List<String> jarNames(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(directory)) {
            List<String> names = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".jar"))
                    .forEach(names::add);
            names.sort(Comparator.naturalOrder());
            return names;
        }
    }
}
