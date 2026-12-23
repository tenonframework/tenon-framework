package org.tenonframework.web.adapt;

import java.nio.charset.StandardCharsets;

/**
 * Builds {@code Content-Disposition} header values for file downloads.
 *
 * <p>Both the legacy {@code filename} parameter (ASCII-only fallback) and the RFC 5987
 * {@code filename*} parameter (UTF-8 percent-encoded) are emitted, so non-ASCII file names
 * work in modern browsers while older clients still get a readable name. Characters that
 * could break out of the quoted parameter or inject headers are stripped from the fallback.</p>
 *
 * @author Tang
 */
public final class ContentDisposition {

    private ContentDisposition() {
    }

    /**
     * Builds an attachment header value for the given file name.
     * @param filename the file name, or {@code null} for a bare {@code attachment}
     * @return the header value
     */
    public static String attachment(String filename) {
        return format("attachment", filename);
    }

    /**
     * Builds a header value with the given disposition type.
     * @param type {@code attachment} or {@code inline}
     * @param filename the file name, or {@code null} to omit both parameters
     * @return the header value
     */
    public static String format(String type, String filename) {
        String disposition = type == null || type.trim().isEmpty() ? "attachment" : type.trim();
        if (filename == null || filename.isEmpty()) {
            return disposition;
        }
        return disposition + "; filename=\"" + asciiFallback(filename) + "\"; "
                + "filename*=UTF-8''" + encode(filename);
    }

    /**
     * Produces a safe quoted-string parameter, replacing non-ASCII and dangerous characters.
     */
    private static String asciiFallback(String filename) {
        StringBuilder out = new StringBuilder(filename.length());
        for (int i = 0; i < filename.length(); i++) {
            char c = filename.charAt(i);
            if (c >= 0x20 && c < 0x7f && c != '"' && c != '\\' && c != '/' && c != ';') {
                out.append(c);
            } else {
                out.append('_');
            }
        }
        String result = out.toString().trim();
        return result.isEmpty() ? "download" : result;
    }

    /**
     * Percent-encodes UTF-8 bytes, keeping only RFC 5987 attribute characters unescaped.
     */
    private static String encode(String filename) {
        byte[] bytes = filename.getBytes(StandardCharsets.UTF_8);
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            int v = b & 0xff;
            if ((v >= 'A' && v <= 'Z') || (v >= 'a' && v <= 'z') || (v >= '0' && v <= '9')
                    || v == '!' || v == '#' || v == '$' || v == '&' || v == '+' || v == '-'
                    || v == '.' || v == '^' || v == '_' || v == '`' || v == '|' || v == '~') {
                out.append((char) v);
            } else {
                out.append('%');
                out.append(Character.toUpperCase(Character.forDigit(v >> 4, 16)));
                out.append(Character.toUpperCase(Character.forDigit(v & 0xf, 16)));
            }
        }
        return out.toString();
    }
}
