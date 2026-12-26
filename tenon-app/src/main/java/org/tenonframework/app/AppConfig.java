package org.tenonframework.app;

import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.ShutdownConfig;
import org.tenonframework.web.config.WebConfig;

/**
 * Application configuration resolved from {@code config.yml}.
 *
 * @author Tang
 */
public final class AppConfig {

    private String name = "tenon-app";
    private int port = 8080;
    private String env = "dev";
    /** Default queue capacity factor applied to {@link #bizThreads}. */
    public static final int DEFAULT_QUEUE_CAPACITY_FACTOR = 10;
    /** Minimum automatic queue capacity for small thread pools. */
    public static final int MIN_DEFAULT_QUEUE_CAPACITY = 100;
    /** Default maximum wait time in the business queue before rejecting a request. */
    public static final long DEFAULT_BIZ_QUEUE_TIMEOUT_MILLIS = 2000L;

    private int bizThreads = Math.max(2, Runtime.getRuntime().availableProcessors() * 2);
    private boolean virtualThreads = false;
    /** Non-positive value means use the automatic default derived from {@link #bizThreads}. */
    private int bizQueueCapacity;
    private long bizQueueTimeoutMillis = DEFAULT_BIZ_QUEUE_TIMEOUT_MILLIS;
    private final WebConfig web = new WebConfig();
    private final ShutdownConfig shutdown = new ShutdownConfig();

    /**
     * Returns the application name.
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the application name.
     * @param name the name
     */
    public void setName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name.trim();
        }
    }

    /**
     * Returns the HTTP server port.
     * @return the port
     */
    public int getPort() {
        return port;
    }

    /**
     * Sets the HTTP server port.
     * @param port the port
     */
    public void setPort(int port) {
        if (port > 0 && port <= 65535) {
            this.port = port;
        }
    }

    /**
     * Returns the active environment profile.
     * @return the env
     */
    public String getEnv() {
        return env;
    }

    /**
     * Sets the active environment profile.
     * @param env the env
     */
    public void setEnv(String env) {
        if (env != null && !env.trim().isEmpty()) {
            this.env = env.trim();
        }
    }

    /**
     * Returns the maximum number of concurrent business tasks.
     * <p>When virtual threads are enabled this value is enforced by a semaphore, not by a
     * fixed-size thread pool.</p>
     * @return the business concurrency limit
     */
    public int getBizThreads() {
        return bizThreads;
    }

    /**
     * Sets the maximum number of concurrent business tasks.
     * @param bizThreads the business concurrency limit
     */
    public void setBizThreads(int bizThreads) {
        if (bizThreads > 0) {
            this.bizThreads = bizThreads;
        }
    }

    /**
     * Returns the bounded capacity of the business task queue.
     * <p>When not explicitly configured, the capacity is {@code max(100, bizThreads * 10)} so
     * overload is rejected with HTTP 503 instead of growing the queue without limit.</p>
     * @return the queue capacity
     */
    public int getBizQueueCapacity() {
        return bizQueueCapacity > 0 ? bizQueueCapacity
                : Math.max(MIN_DEFAULT_QUEUE_CAPACITY, bizThreads * DEFAULT_QUEUE_CAPACITY_FACTOR);
    }

    /**
     * Sets the bounded capacity of the business task queue.
     * @param bizQueueCapacity the queue capacity; non-positive values are ignored
     */
    public void setBizQueueCapacity(int bizQueueCapacity) {
        if (bizQueueCapacity > 0) {
            this.bizQueueCapacity = bizQueueCapacity;
        }
    }

    /**
     * Returns the maximum time a request may wait in the business queue before failing fast.
     * @return the timeout in milliseconds, or {@code 0} to disable queue waiting timeout
     */
    public long getBizQueueTimeoutMillis() {
        return bizQueueTimeoutMillis;
    }

    /**
     * Sets the maximum time a request may wait in the business queue before failing fast.
     * @param bizQueueTimeoutMillis the timeout in milliseconds; {@code 0} disables the check
     */
    public void setBizQueueTimeoutMillis(long bizQueueTimeoutMillis) {
        this.bizQueueTimeoutMillis = Math.max(0L, bizQueueTimeoutMillis);
    }

    /**
     * Returns whether business tasks run on virtual threads.
     * @return {@code true} when virtual threads are enabled
     */
    public boolean isVirtualThreads() {
        return virtualThreads;
    }

    /**
     * Enables or disables virtual threads for business tasks.
     * @param virtualThreads the flag
     */
    public void setVirtualThreads(boolean virtualThreads) {
        this.virtualThreads = virtualThreads;
    }

    /**
     * Returns the web-layer configuration.
     * @return the web configuration, never {@code null}
     */
    public WebConfig getWeb() {
        return web;
    }

    /**
     * Returns the graceful-shutdown timeout configuration.
     * @return the shutdown configuration, never {@code null}
     */
    public ShutdownConfig getShutdown() {
        return shutdown;
    }

    /**
     * Returns the multipart upload configuration.
     * @return the multipart configuration, never {@code null}
     * @deprecated Use {@link #getWeb()} and {@link WebConfig#getMultipart()} instead.
     */
    @Deprecated
    public MultipartConfig getMultipart() {
        return web.getMultipart();
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "AppConfig{name='" + name + "', port=" + port + ", env='" + env
                + "', bizThreads=" + bizThreads + ", virtualThreads=" + virtualThreads
                + ", bizQueueCapacity=" + getBizQueueCapacity()
                + ", bizQueueTimeoutMillis=" + bizQueueTimeoutMillis
                + ", web=" + web + ", shutdown=" + shutdown + "}";
    }
}
