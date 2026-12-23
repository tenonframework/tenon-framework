package com.example.web.download;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Binary fixtures shared by the download controller and its HTTP tests. The temporary file is
 * created from {@code java.io.tmpdir}, which is always available when the JVM starts.
 *
 * @author Tang
 */
public final class DownloadFixtures {

    /** Small binary payload used for in-memory raw bodies. */
    public static final byte[] RAW = raw();

    /** Larger binary payload used to verify streamed responses are complete. */
    public static final byte[] PAYLOAD = payload();

    /** A real file holding {@link #PAYLOAD}, used by {@code StreamBody.of(Path)}. */
    public static final Path FILE = file();

    private DownloadFixtures() {
    }

    private static byte[] raw() {
        byte[] bytes = new byte[512];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i * 7 + 1);
        }
        return bytes;
    }

    private static byte[] payload() {
        byte[] bytes = new byte[256 * 1024];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i * 31 + 7);
        }
        return bytes;
    }

    private static Path file() {
        try {
            Path path = Files.createTempFile("tenon-download-", ".bin");
            Files.write(path, PAYLOAD);
            path.toFile().deleteOnExit();
            return path;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create download fixture", e);
        }
    }
}
