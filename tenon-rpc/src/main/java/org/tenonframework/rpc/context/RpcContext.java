package org.tenonframework.rpc.context;

import org.tenonframework.core.thread.ThreadValue;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * ThreadValue-backed metadata carrier propagated across remote calls.
 *
 * <p>On Java 25 the metadata is bound through a {@link ThreadValue} Scoped Value, so it is
 * automatically visible to child threads created inside a structured scope; on Java 17 to 24
 * the same API falls back to a ThreadLocal with save/restore semantics. Transports carry
 * {@link #headers()} alongside the request and re-bind them on the receiving side with
 * {@link #callWith(Map, Callable)}.</p>
 *
 * @author Tang
 */
public final class RpcContext {

    /** Default prefix applied to metadata keys on the wire. */
    public static final String DEFAULT_PREFIX = "x-tenon-";

    private static final ThreadValue<Map<String, String>> METADATA = ThreadValue.newInstance();

    private static volatile String prefix = DEFAULT_PREFIX;
    private static volatile boolean enabled = true;

    private RpcContext() {
    }

    /**
     * Configures propagation from {@code rpc.propagation} settings.
     * @param configuredPrefix the wire key prefix, or {@code null} to keep the default
     * @param propagationEnabled whether metadata propagation is active
     */
    public static void configure(String configuredPrefix, boolean propagationEnabled) {
        prefix = configuredPrefix == null || configuredPrefix.trim().isEmpty()
                ? DEFAULT_PREFIX : configuredPrefix.trim();
        enabled = propagationEnabled;
    }

    /**
     * Returns the active wire key prefix.
     * @return the prefix
     */
    public static String prefix() {
        return prefix;
    }

    /**
     * Returns whether metadata propagation is enabled.
     * @return {@code true} when enabled
     */
    public static boolean enabled() {
        return enabled;
    }

    /**
     * Converts a logical key to its wire key.
     * @param key the logical key
     * @return the wire key
     */
    public static String wireKey(String key) {
        return prefix + key;
    }

    /**
     * Strips the configured wire prefix from a key when present.
     * @param key the wire key
     * @return the logical key, or {@code null} when the key is not prefixed
     */
    public static String logicalKey(String key) {
        if (key == null || !key.startsWith(prefix)) {
            return null;
        }
        String logical = key.substring(prefix.length());
        return logical.isEmpty() ? null : logical;
    }

    /**
     * Returns an unmodifiable snapshot of the current logical metadata.
     * @return the headers, never {@code null}
     */
    public static Map<String, String> headers() {
        Map<String, String> current = METADATA.get();
        return current == null ? Collections.emptyMap() : Collections.unmodifiableMap(current);
    }

    /**
     * Returns one metadata value.
     * @param key the logical key
     * @return the value, or {@code null} when absent
     */
    public static String get(String key) {
        return headers().get(key);
    }

    /**
     * Binds one logical metadata value in the current scope or thread.
     * @param key the logical key
     * @param value the value
     */
    public static void put(String key, String value) {
        if (key == null || key.trim().isEmpty() || !enabled) {
            return;
        }
        Map<String, String> copy = new LinkedHashMap<>(headers());
        if (value == null) {
            copy.remove(key);
        } else {
            copy.put(key, value);
        }
        METADATA.set(Collections.unmodifiableMap(copy));
    }

    /**
     * Removes one logical metadata value.
     * @param key the logical key
     */
    public static void remove(String key) {
        if (key == null || !enabled) {
            return;
        }
        Map<String, String> copy = new LinkedHashMap<>(headers());
        copy.remove(key);
        METADATA.set(Collections.unmodifiableMap(copy));
    }

    /**
     * Clears all metadata in the current scope or thread.
     */
    public static void clear() {
        METADATA.remove();
    }

    /**
     * Calls a task with the given logical metadata bound in a new ThreadValue scope.
     * @param headers the logical metadata, may be {@code null}
     * @param task the task
     * @param <T> the result type
     * @return the task result
     * @throws Exception when the task fails
     */
    public static <T> T callWith(Map<String, String> headers, Callable<T> task) throws Exception {
        Map<String, String> snapshot = enabled && headers != null && !headers.isEmpty()
                ? Collections.unmodifiableMap(new LinkedHashMap<>(headers))
                : Collections.emptyMap();
        return METADATA.callWhere(snapshot, task);
    }

    /**
     * Captures current metadata and re-binds it when the runnable executes on another thread.
     * @param task the task
     * @return the wrapped runnable
     */
    public static Runnable wrap(Runnable task) {
        Map<String, String> captured = headers();
        return () -> {
            try {
                callWith(captured, () -> {
                    task.run();
                    return null;
                });
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException("RPC context task failed", e);
            }
        };
    }

    /**
     * Captures current metadata and re-binds it when the callable executes on another thread.
     * @param task the task
     * @param <T> the result type
     * @return the wrapped callable
     */
    public static <T> Callable<T> wrap(Callable<T> task) {
        Map<String, String> captured = headers();
        return () -> callWith(captured, task);
    }
}
