package org.tenonframework.rpc.grpc.codec;

import io.grpc.Metadata;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Caches {@link Metadata.Key} instances for ASCII gRPC header names.
 *
 * <p>{@code Metadata.Key.of} validates and allocates a new key on every call; RPC metadata names
 * are a small, bounded set, so caching removes that allocation from the hot invocation path.</p>
 *
 * @author Tang
 */
public final class MetadataKeys {

    private static final ConcurrentHashMap<String, Metadata.Key<String>> CACHE = new ConcurrentHashMap<>();

    private MetadataKeys() {
    }

    /**
     * Returns a cached ASCII string key for the given header name.
     * @param name the header name
     * @return the metadata key
     * @throws IllegalArgumentException when the name is not a valid gRPC header name
     */
    public static Metadata.Key<String> of(String name) {
        return CACHE.computeIfAbsent(name,
                key -> Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER));
    }
}
