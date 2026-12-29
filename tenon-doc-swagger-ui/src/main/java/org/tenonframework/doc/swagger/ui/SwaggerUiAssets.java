package org.tenonframework.doc.swagger.ui;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Locates and reads the bundled Swagger UI WebJar resources from the classpath. The WebJar version
 * is discovered at runtime so upgrading {@code org.webjars:swagger-ui} requires no code change.
 *
 * @author Tang
 */
final class SwaggerUiAssets {

    static final String WEBJAR_ROOT = "META-INF/resources/webjars/swagger-ui/";
    private static final String MARKER = "swagger-initializer.js";
    private static final Log LOG = LogFactory.getLog(SwaggerUiAssets.class);

    private final String root;

    SwaggerUiAssets() {
        this(discoverRoot());
    }

    SwaggerUiAssets(String root) {
        this.root = root;
    }

    boolean available() {
        return root != null;
    }

    /**
     * Returns the discovered WebJar root, or {@code null} when the WebJar is absent.
     * @return the root path without a trailing slash
     */
    String root() {
        return root;
    }

    /**
     * Opens a resource relative to the WebJar root, or {@code null} when absent or invalid.
     * @param relativePath the normalized relative path
     * @return the resource stream
     */
    InputStream open(String relativePath) {
        if (!available() || !safeRelativePath(relativePath)) {
            return null;
        }
        String resource = root + "/" + relativePath;
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        InputStream in = context != null ? context.getResourceAsStream(resource) : null;
        return in != null ? in : SwaggerUiAssets.class.getClassLoader().getResourceAsStream(resource);
    }

    /**
     * Reads the bundled {@code index.html} and injects a base href plus the configured title.
     * @param uiPath the UI path prefix
     * @param title the browser page title
     * @return the HTML bytes, or {@code null} when the WebJar is unavailable
     * @throws IOException if reading fails
     */
    byte[] indexHtml(String uiPath, String title) throws IOException {
        String html;
        try (InputStream in = open("index.html")) {
            if (in == null) {
                return null;
            }
            html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String base = escapeHtml(uiPath.endsWith("/") ? uiPath : uiPath + "/");
        html = html.replace("<head>", "<head>\n    <base href=\"" + base + "\" />");
        html = html.replace("<title>Swagger UI</title>",
                "<title>" + escapeHtml(title) + "</title>");
        return html.getBytes(StandardCharsets.UTF_8);
    }

    static boolean safeRelativePath(String path) {
        if (path == null || path.isEmpty() || path.startsWith("/") || path.endsWith("/")
                || path.contains("//") || path.contains("\\") || path.contains("..")
                || path.indexOf('\0') >= 0) {
            return false;
        }
        for (int i = 0; i < path.length(); i++) {
            char ch = path.charAt(i);
            boolean allowed = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '.' || ch == '-' || ch == '_' || ch == '/';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }

    private static String escapeHtml(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String discoverRoot() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) {
            loader = SwaggerUiAssets.class.getClassLoader();
        }
        if (loader == null) {
            return null;
        }
        String best = null;
        try {
            Enumeration<URL> urls = loader.getResources(WEBJAR_ROOT);
            while (urls.hasMoreElements()) {
                String candidate = versionFromUrl(urls.nextElement());
                if (candidate != null && (best == null || candidate.compareTo(best) > 0)) {
                    best = candidate;
                }
            }
        } catch (IOException e) {
            LOG.debug("Could not discover Swagger UI WebJar: " + e.getMessage());
        }
        if (best == null) {
            LOG.warn("Swagger UI WebJar not found on classpath; add org.webjars:swagger-ui");
        } else {
            LOG.info("Embedded Swagger UI WebJar version " + best);
        }
        return best == null ? null : WEBJAR_ROOT + best;
    }

    private static String versionFromUrl(URL url) {
        if ("jar".equals(url.getProtocol())) {
            try {
                JarURLConnection connection = (JarURLConnection) url.openConnection();
                JarFile jar = connection.getJarFile();
                String markerSuffix = "/" + MARKER;
                String best = null;
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.startsWith(WEBJAR_ROOT) && name.endsWith(markerSuffix)) {
                        String version = name.substring(WEBJAR_ROOT.length(),
                                name.length() - markerSuffix.length());
                        if (!version.isEmpty() && version.indexOf('/') < 0
                                && (best == null || version.compareTo(best) > 0)) {
                            best = version;
                        }
                    }
                }
                return best;
            } catch (IOException e) {
                LOG.debug("Could not inspect Swagger UI jar " + url + ": " + e.getMessage());
                return null;
            }
        }
        if ("file".equals(url.getProtocol())) {
            try {
                Path dir = Paths.get(url.toURI());
                String best = null;
                try (Stream<Path> children = Files.list(dir)) {
                    for (Path child : children.toList()) {
                        if (Files.isDirectory(child)
                                && Files.isRegularFile(child.resolve(MARKER))) {
                            String version = child.getFileName().toString();
                            if (best == null || version.compareTo(best) > 0) {
                                best = version;
                            }
                        }
                    }
                }
                return best;
            } catch (Exception e) {
                LOG.debug("Could not inspect Swagger UI directory " + url + ": " + e.getMessage());
                return null;
            }
        }
        return null;
    }
}
