package org.tenonframework.server.config;

/**
 * Embedded Tomcat settings read from {@code server.tomcat} in {@code config.yml}.
 *
 * <p>A value of {@code 0} means "not set": the provider falls back to its own connector
 * default.</p>
 *
 * @author Tang
 */
public final class TomcatConfig {

    /** Default connector connection timeout in milliseconds. */
    public static final int DEFAULT_CONNECTION_TIMEOUT = 20000;
    /** Default connector keep-alive timeout in milliseconds. */
    public static final int DEFAULT_KEEP_ALIVE_TIMEOUT = 30000;
    /** Default processor cache size. */
    public static final int DEFAULT_PROCESSOR_CACHE = 500;

    /**
     * Returns the default connector maximum worker thread count.
     * @return {@code max(4, CPU cores * 2)}
     */
    public static int defaultMaxThreads() {
        return Math.max(4, Runtime.getRuntime().availableProcessors() * 2);
    }

    private int maxThreads;
    private int minSpareThreads;
    private int connectionTimeout;
    private int keepAliveTimeout;
    private int processorCache;

    /**
     * Returns the configured maximum worker threads, or {@code 0} for
     * {@link #defaultMaxThreads()}.
     * @return the maximum thread count
     */
    public int getMaxThreads() {
        return maxThreads;
    }

    /**
     * Sets the maximum worker threads. Values below {@code 1} are ignored.
     * @param maxThreads the maximum thread count
     */
    public void setMaxThreads(int maxThreads) {
        if (maxThreads > 0) {
            this.maxThreads = maxThreads;
        }
    }

    /**
     * Returns the configured minimum spare threads, or {@code 0} for automatic sizing.
     * @return the minimum spare thread count
     */
    public int getMinSpareThreads() {
        return minSpareThreads;
    }

    /**
     * Sets the minimum spare threads. Values below {@code 1} are ignored.
     * @param minSpareThreads the minimum spare thread count
     */
    public void setMinSpareThreads(int minSpareThreads) {
        if (minSpareThreads > 0) {
            this.minSpareThreads = minSpareThreads;
        }
    }

    /**
     * Returns the configured connection timeout in milliseconds, or {@code 0} for the default.
     * @return the connection timeout in milliseconds
     */
    public int getConnectionTimeout() {
        return connectionTimeout;
    }

    /**
     * Sets the connection timeout in milliseconds. Values below {@code 1} are ignored.
     * @param connectionTimeout the connection timeout in milliseconds
     */
    public void setConnectionTimeout(int connectionTimeout) {
        if (connectionTimeout > 0) {
            this.connectionTimeout = connectionTimeout;
        }
    }

    /**
     * Returns the configured keep-alive timeout in milliseconds, or {@code 0} for the default.
     * @return the keep-alive timeout in milliseconds
     */
    public int getKeepAliveTimeout() {
        return keepAliveTimeout;
    }

    /**
     * Sets the keep-alive timeout in milliseconds. Values below {@code 1} are ignored.
     * @param keepAliveTimeout the keep-alive timeout in milliseconds
     */
    public void setKeepAliveTimeout(int keepAliveTimeout) {
        if (keepAliveTimeout > 0) {
            this.keepAliveTimeout = keepAliveTimeout;
        }
    }

    /**
     * Returns the configured processor cache size, or {@code 0} for the default.
     * @return the processor cache size
     */
    public int getProcessorCache() {
        return processorCache;
    }

    /**
     * Sets the processor cache size. Values below {@code 1} are ignored.
     * @param processorCache the processor cache size
     */
    public void setProcessorCache(int processorCache) {
        if (processorCache > 0) {
            this.processorCache = processorCache;
        }
    }

    @Override
    public String toString() {
        return "TomcatConfig{maxThreads=" + maxThreads + ", minSpareThreads=" + minSpareThreads
                + ", connectionTimeout=" + connectionTimeout + ", keepAliveTimeout=" + keepAliveTimeout
                + ", processorCache=" + processorCache + "}";
    }
}
