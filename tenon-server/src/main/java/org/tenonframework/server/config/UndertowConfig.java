package org.tenonframework.server.config;

/**
 * Undertow-specific settings read from {@code server.undertow} in {@code config.yml}.
 *
 * <p>A value of {@code 0} means "not set": the provider falls back to its own container
 * default.</p>
 *
 * @author Tang
 */
public final class UndertowConfig {

    /** Default Undertow buffer size in bytes. */
    public static final int DEFAULT_BUFFER_SIZE = 16 * 1024;

    /**
     * Returns the default XNIO worker thread count.
     * @return {@code max(4, CPU cores * 2)}
     */
    public static int defaultWorkerThreads() {
        return Math.max(4, Runtime.getRuntime().availableProcessors() * 2);
    }

    private int ioThreads;
    private int workerThreads;
    private int bufferSize;

    /**
     * Returns the configured XNIO IO thread count, or {@code 0} for automatic sizing.
     * @return the IO thread count
     */
    public int getIoThreads() {
        return ioThreads;
    }

    /**
     * Sets the XNIO IO thread count. Values below {@code 1} are ignored.
     * @param ioThreads the IO thread count
     */
    public void setIoThreads(int ioThreads) {
        if (ioThreads > 0) {
            this.ioThreads = ioThreads;
        }
    }

    /**
     * Returns the configured XNIO worker thread count, or {@code 0} for
     * {@link #defaultWorkerThreads()}.
     * @return the worker thread count
     */
    public int getWorkerThreads() {
        return workerThreads;
    }

    /**
     * Sets the XNIO worker thread count. Values below {@code 1} are ignored.
     * @param workerThreads the worker thread count
     */
    public void setWorkerThreads(int workerThreads) {
        if (workerThreads > 0) {
            this.workerThreads = workerThreads;
        }
    }

    /**
     * Returns the configured buffer size in bytes, or {@code 0} for {@link #DEFAULT_BUFFER_SIZE}.
     * @return the buffer size in bytes
     */
    public int getBufferSize() {
        return bufferSize;
    }

    /**
     * Sets the buffer size in bytes. Values below {@code 1} are ignored.
     * @param bufferSize the buffer size in bytes
     */
    public void setBufferSize(int bufferSize) {
        if (bufferSize > 0) {
            this.bufferSize = bufferSize;
        }
    }

    @Override
    public String toString() {
        return "UndertowConfig{ioThreads=" + ioThreads + ", workerThreads=" + workerThreads
                + ", bufferSize=" + bufferSize + "}";
    }
}
