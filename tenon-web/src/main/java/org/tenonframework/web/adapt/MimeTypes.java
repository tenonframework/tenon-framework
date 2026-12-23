package org.tenonframework.web.adapt;

import java.util.Locale;

/**
 * Infers HTTP content types from file names and extensions.
 *
 * <p>Shared by static resource serving and file downloads so both paths produce consistent
 * {@code Content-Type} headers. Unknown extensions fall back to
 * {@code application/octet-stream}.</p>
 *
 * @author Tang
 */
public final class MimeTypes {

    /** Content type used when the extension is not recognized. */
    public static final String OCTET_STREAM = "application/octet-stream";

    private MimeTypes() {
    }

    /**
     * Guesses the content type for the given path or file name.
     * @param path the path or file name
     * @return the content type, never {@code null}
     */
    public static String guess(String path) {
        String name = (path == null ? "" : path).toLowerCase(Locale.ROOT);
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        int dot = name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot + 1) : "";
        String type;
        switch (ext) {
            case "html":
            case "htm":
                type = "text/html";
                break;
            case "css":
                type = "text/css";
                break;
            case "js":
            case "mjs":
                type = "application/javascript";
                break;
            case "json":
                type = "application/json";
                break;
            case "svg":
                type = "image/svg+xml";
                break;
            case "png":
            case "jpg":
            case "jpeg":
            case "gif":
            case "webp":
            case "ico":
                type = "image/" + ("jpg".equals(ext) ? "jpeg" : ext);
                break;
            case "txt":
            case "log":
            case "csv":
                type = "text/plain";
                break;
            case "xml":
                type = "application/xml";
                break;
            case "pdf":
                type = "application/pdf";
                break;
            case "zip":
                type = "application/zip";
                break;
            case "woff":
                type = "font/woff";
                break;
            case "woff2":
                type = "font/woff2";
                break;
            case "map":
                type = "application/json";
                break;
            default:
                type = OCTET_STREAM;
                break;
        }
        if (type.startsWith("text/") || "application/javascript".equals(type)
                || "application/json".equals(type) || "image/svg+xml".equals(type)) {
            return type + "; charset=UTF-8";
        }
        return type;
    }
}
