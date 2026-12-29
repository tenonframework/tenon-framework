package org.tenonframework.doc.swagger.ui;

import java.nio.charset.StandardCharsets;

/**
 * Renders the {@code swagger-initializer.js} script that boots Swagger UI against the
 * application's OpenAPI 3.1 document.
 *
 * @author Tang
 */
final class SwaggerUiInitializer {

    private SwaggerUiInitializer() {
    }

    /**
     * Builds the initializer script bytes for the given configuration.
     * @param config the resolved configuration
     * @return the UTF-8 encoded JavaScript source
     */
    static byte[] render(SwaggerUiConfiguration config) {
        String docPath = validateDocPath(config.getDocPath());
        String script = "window.onload = function () {\n"
                + "  window.ui = SwaggerUIBundle({\n"
                + "    url: " + jsString(docPath) + ",\n"
                + "    dom_id: '#swagger-ui',\n"
                + "    deepLinking: " + config.isDeepLinking() + ",\n"
                + "    tryItOutEnabled: " + config.isTryItOutEnabled() + ",\n"
                + "    persistAuthorization: " + config.isPersistAuthorization() + ",\n"
                + "    docExpansion: " + jsString(config.getDocExpansion()) + ",\n"
                + "    presets: [\n"
                + "      SwaggerUIBundle.presets.apis,\n"
                + "      SwaggerUIStandalonePreset\n"
                + "    ],\n"
                + "    plugins: [\n"
                + "      SwaggerUIBundle.plugins.DownloadUrl\n"
                + "    ],\n"
                + "    layout: \"StandaloneLayout\"\n"
                + "  });\n"
                + "};\n";
        return script.getBytes(StandardCharsets.UTF_8);
    }

    private static String validateDocPath(String path) {
        if (path == null || !path.startsWith("/") || path.contains("..")
                || path.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid doc.swagger-ui.doc-path: " + path);
        }
        for (int i = 0; i < path.length(); i++) {
            char ch = path.charAt(i);
            boolean allowed = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '/' || ch == '.' || ch == '_'
                    || ch == '-' || ch == '?' || ch == '=' || ch == '&' || ch == '%';
            if (!allowed) {
                throw new IllegalArgumentException("Invalid doc.swagger-ui.doc-path: " + path);
            }
        }
        return path;
    }

    private static String jsString(String value) {
        StringBuilder escaped = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '\\' -> escaped.append("\\\\");
                case '"' -> escaped.append("\\\"");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) ch));
                    } else {
                        escaped.append(ch);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }
}
