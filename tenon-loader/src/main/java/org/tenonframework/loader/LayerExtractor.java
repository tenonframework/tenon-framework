package org.tenonframework.loader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Extracts the Docker layers declared in {@code BOOT-INF/layers.idx} when launched in
 * {@code -Dtenon.jarmode=tools} mode.
 *
 * <p>Supported commands:</p>
 * <ul>
 *     <li>{@code list-layers} prints the layer names in copy order.</li>
 *     <li>{@code extract --layers --destination <dir>} writes each layer into
 *     {@code <dir>/<layer>/} preserving the archive entry paths.</li>
 * </ul>
 *
 * @author Tang
 */
public final class LayerExtractor {

    private LayerExtractor() {
    }

    /**
     * Runs the requested tools command against the given archive or exploded directory.
     * @param root the executable jar or exploded layer root
     * @param args command line arguments
     * @throws IOException if the index or archive cannot be read
     */
    public static void run(Path root, String[] args) throws IOException {
        String[] safeArgs = args == null ? new String[0] : args;
        Map<String, List<String>> layers = readLayers(root);
        if (safeArgs.length == 0 || "help".equals(safeArgs[0])) {
            printUsage();
            return;
        }
        if ("list-layers".equals(safeArgs[0])) {
            layers.keySet().forEach(System.out::println);
            return;
        }
        if ("extract".equals(safeArgs[0])) {
            Path destination = null;
            for (int i = 1; i < safeArgs.length; i++) {
                if ("--destination".equals(safeArgs[i]) && i + 1 < safeArgs.length) {
                    destination = Path.of(safeArgs[++i]);
                }
            }
            if (destination == null) {
                throw new IllegalArgumentException("extract requires --destination <dir>");
            }
            extract(root, layers, destination);
            return;
        }
        throw new IllegalArgumentException("Unknown tools command: " + safeArgs[0]);
    }

    private static void printUsage() {
        System.out.println("Usage:");
        System.out.println("  java -Dtenon.jarmode=tools -jar <app.jar> list-layers");
        System.out.println("  java -Dtenon.jarmode=tools -jar <app.jar> extract --layers --destination <dir>");
    }

    /**
     * Reads the layer index from the executable jar or exploded directory.
     * @param root the executable jar or exploded directory
     * @return layer names mapped to their entry paths, in index order
     * @throws IOException if the index is missing or invalid
     */
    public static Map<String, List<String>> readLayers(Path root) throws IOException {
        String content;
        if (Files.isDirectory(root)) {
            Path index = root.resolve("BOOT-INF/layers.idx");
            if (!Files.isRegularFile(index)) {
                throw new IOException("Layer index not found: " + index);
            }
            content = Files.readString(index, StandardCharsets.UTF_8);
        } else {
            try (ZipFile zip = new ZipFile(root.toFile())) {
                ZipEntry entry = zip.getEntry("BOOT-INF/layers.idx");
                if (entry == null) {
                    throw new IOException("Layer index not found in " + root);
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        return parse(content);
    }

    /**
     * Parses the {@code layers.idx} YAML list format.
     * @param content the index content
     * @return layer names mapped to entry paths, in index order
     */
    public static Map<String, List<String>> parse(String content) {
        Map<String, List<String>> layers = new LinkedHashMap<>();
        String current = null;
        for (String line : content.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("- \"") && trimmed.endsWith("\":")) {
                current = trimmed.substring(3, trimmed.length() - 2);
                layers.putIfAbsent(current, new ArrayList<>());
            } else if (trimmed.startsWith("- \"") && trimmed.endsWith("\"")) {
                if (current == null) {
                    throw new IllegalArgumentException("Entry before layer header: " + line);
                }
                layers.get(current).add(trimmed.substring(3, trimmed.length() - 1));
            }
        }
        return layers;
    }

    private static void extract(Path root, Map<String, List<String>> layers, Path destination)
            throws IOException {
        Files.createDirectories(destination);
        Path destinationBase = destination.toAbsolutePath().normalize();
        if (Files.isDirectory(root)) {
            for (Map.Entry<String, List<String>> layer : layers.entrySet()) {
                Path layerDir = safeLayerDir(destinationBase, layer.getKey());
                Files.createDirectories(layerDir);
                for (String entry : layer.getValue()) {
                    Path source = root.resolve(entry);
                    Path target = safeTarget(layerDir, entry);
                    if (Files.isDirectory(source)) {
                        copyDirectory(source, target);
                    } else if (Files.isRegularFile(source)) {
                        Files.createDirectories(target.getParent());
                        Files.copy(source, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            return;
        }
        try (ZipFile zip = new ZipFile(root.toFile())) {
            for (Map.Entry<String, List<String>> layer : layers.entrySet()) {
                Path layerDir = safeLayerDir(destinationBase, layer.getKey());
                Files.createDirectories(layerDir);
                for (String entry : layer.getValue()) {
                    safeTarget(layerDir, entry);
                    if (entry.endsWith("/")) {
                        Enumeration<? extends ZipEntry> all = zip.entries();
                        while (all.hasMoreElements()) {
                            ZipEntry nested = all.nextElement();
                            if (nested.getName().startsWith(entry)) {
                                writeZipEntry(zip, nested, layerDir);
                            }
                        }
                    } else {
                        ZipEntry zipEntry = zip.getEntry(entry);
                        if (zipEntry != null) {
                            writeZipEntry(zip, zipEntry, layerDir);
                        }
                    }
                }
            }
        }
    }

    private static Path safeLayerDir(Path destinationBase, String name) throws IOException {
        Path layerDir = safeTarget(destinationBase, name);
        if (!Files.isSymbolicLink(layerDir)) {
            return layerDir;
        }
        throw new IOException("Illegal layer name: " + name);
    }

    private static Path safeTarget(Path base, String name) throws IOException {
        if (name == null || name.isEmpty() || name.startsWith("/") || name.contains("\\")
                || name.indexOf('\0') >= 0) {
            throw new IOException("Illegal layer entry: " + name);
        }
        for (String part : name.split("/", -1)) {
            if ("..".equals(part)) {
                throw new IOException("Illegal layer entry: " + name);
            }
        }
        Path target = base.resolve(name).normalize();
        if (!target.startsWith(base) || target.equals(base)) {
            throw new IOException("Illegal layer entry: " + name);
        }
        return target;
    }

    private static void writeZipEntry(ZipFile zip, ZipEntry entry, Path layerDir) throws IOException {
        Path target = safeTarget(layerDir.normalize(), entry.getName());
        if (entry.isDirectory()) {
            Files.createDirectories(target);
        } else {
            Files.createDirectories(target.getParent());
            try (InputStream in = zip.getInputStream(entry)) {
                Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void copyDirectory(Path source, Path target) throws IOException {
        Files.createDirectories(target);
        try (var stream = Files.list(source)) {
            for (Path child : stream.toList()) {
                if (Files.isDirectory(child)) {
                    copyDirectory(child, target.resolve(child.getFileName()));
                } else {
                    Files.copy(child, target.resolve(child.getFileName()),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
