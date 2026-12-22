package org.tenonframework.web.config;

/**
 * Timeouts used by {@code TenonServer.stop()} during graceful shutdown.
 *
 * <p>All values are in seconds and can be configured under the {@code app.shutdown} section of
 * {@code config.yml}:</p>
 * <pre>
 * app:
 *   shutdown:
 *     drain-timeout-seconds: 30
 *     force-timeout-seconds: 5
 *     netty-quiet-period-seconds: 0
 *     netty-timeout-seconds: 10
 * </pre>
 *
 * <ul>
 *   <li>{@code drainTimeoutSeconds} — how long to wait for in-flight business tasks to finish
 *       after {@link java.util.concurrent.ExecutorService#shutdown()}, before forcing
 *       {@code shutdownNow()}.</li>
 *   <li>{@code forceTimeoutSeconds} — how long to wait after {@code shutdownNow()} for tasks to
 *       actually terminate.</li>
 *   <li>{@code nettyQuietPeriodSeconds} — Netty quiet period passed to
 *       {@code shutdownGracefully(quietPeriod, timeout, unit)}.</li>
 *   <li>{@code nettyTimeoutSeconds} — Netty maximum shutdown wait passed to
 *       {@code shutdownGracefully(quietPeriod, timeout, unit)}.</li>
 * </ul>
 *
 * @author Tang
 */
public final class ShutdownConfig {

    /** Default drain timeout: 30 seconds. */
    public static final int DEFAULT_DRAIN_TIMEOUT_SECONDS = 30;
    /** Default post-interrupt wait: 5 seconds. */
    public static final int DEFAULT_FORCE_TIMEOUT_SECONDS = 5;
    /** Default Netty quiet period: 0 seconds (skip the idle wait). */
    public static final int DEFAULT_NETTY_QUIET_PERIOD_SECONDS = 0;
    /** Default Netty shutdown timeout: 10 seconds. */
    public static final int DEFAULT_NETTY_TIMEOUT_SECONDS = 10;

    private int drainTimeoutSeconds = DEFAULT_DRAIN_TIMEOUT_SECONDS;
    private int forceTimeoutSeconds = DEFAULT_FORCE_TIMEOUT_SECONDS;
    private int nettyQuietPeriodSeconds = DEFAULT_NETTY_QUIET_PERIOD_SECONDS;
    private int nettyTimeoutSeconds = DEFAULT_NETTY_TIMEOUT_SECONDS;

    /**
     * Returns the business-pool drain timeout in seconds.
     * @return the drain timeout
     */
    public int getDrainTimeoutSeconds() {
        return drainTimeoutSeconds;
    }

    /**
     * Sets the business-pool drain timeout in seconds. Negative values are ignored.
     * @param drainTimeoutSeconds the drain timeout
     */
    public void setDrainTimeoutSeconds(int drainTimeoutSeconds) {
        if (drainTimeoutSeconds >= 0) {
            this.drainTimeoutSeconds = drainTimeoutSeconds;
        }
    }

    /**
     * Returns the post-shutdownNow wait in seconds.
     * @return the force timeout
     */
    public int getForceTimeoutSeconds() {
        return forceTimeoutSeconds;
    }

    /**
     * Sets the post-shutdownNow wait in seconds. Negative values are ignored.
     * @param forceTimeoutSeconds the force timeout
     */
    public void setForceTimeoutSeconds(int forceTimeoutSeconds) {
        if (forceTimeoutSeconds >= 0) {
            this.forceTimeoutSeconds = forceTimeoutSeconds;
        }
    }

    /**
     * Returns the Netty quiet period in seconds.
     * @return the quiet period
     */
    public int getNettyQuietPeriodSeconds() {
        return nettyQuietPeriodSeconds;
    }

    /**
     * Sets the Netty quiet period in seconds. Negative values are ignored.
     * @param nettyQuietPeriodSeconds the quiet period
     */
    public void setNettyQuietPeriodSeconds(int nettyQuietPeriodSeconds) {
        if (nettyQuietPeriodSeconds >= 0) {
            this.nettyQuietPeriodSeconds = nettyQuietPeriodSeconds;
        }
    }

    /**
     * Returns the Netty shutdown timeout in seconds.
     * @return the Netty timeout
     */
    public int getNettyTimeoutSeconds() {
        return nettyTimeoutSeconds;
    }

    /**
     * Sets the Netty shutdown timeout in seconds. Negative values are ignored.
     * @param nettyTimeoutSeconds the Netty timeout
     */
    public void setNettyTimeoutSeconds(int nettyTimeoutSeconds) {
        if (nettyTimeoutSeconds >= 0) {
            this.nettyTimeoutSeconds = nettyTimeoutSeconds;
        }
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "ShutdownConfig{drainTimeoutSeconds=" + drainTimeoutSeconds
                + ", forceTimeoutSeconds=" + forceTimeoutSeconds
                + ", nettyQuietPeriodSeconds=" + nettyQuietPeriodSeconds
                + ", nettyTimeoutSeconds=" + nettyTimeoutSeconds + "}";
    }
}
