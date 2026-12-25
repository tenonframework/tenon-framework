package org.tenonframework.rpc.grpc.codec;

import io.grpc.Compressor;

import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.GZIPOutputStream;

/**
 * GZIP message compressor registered with the gRPC compressor registry when
 * {@code rpc.grpc.compression: gzip} is configured.
 *
 * <p>gRPC Java 1.86 ships with gzip decompression built in but no gzip compressor, so Tenon
 * supplies this small adapter to enable compressed payloads on both client and server.</p>
 *
 * @author Tang
 */
public final class GzipCompressor implements Compressor {

    /** Shared compressor instance. */
    public static final GzipCompressor INSTANCE = new GzipCompressor();

    /**
     * Creates a gzip compressor.
     */
    public GzipCompressor() {
    }

    @Override
    public String getMessageEncoding() {
        return "gzip";
    }

    @Override
    public OutputStream compress(OutputStream outputStream) throws IOException {
        return new GZIPOutputStream(outputStream);
    }
}
