package org.tenonframework.rpc.config;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Transport-neutral RPC settings resolved from the {@code rpc} section of {@code config.yml}.
 *
 * @author Tang
 */
public final class RpcConfiguration {

    private boolean enabled = true;
    private long timeoutMillis = 3000;
    private int retries = 2;
    private long retryDelayMillis = 100;
    private Set<String> retryOn = new LinkedHashSet<>(java.util.Arrays.asList(
            "timeout", "connect", "unavailable"));
    private boolean propagationEnabled = true;
    private String propagationPrefix = "x-tenon-";

    /**
     * Returns whether RPC support is enabled.
     * @return {@code true} when enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether RPC support is enabled.
     * @param enabled the flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the default call timeout in milliseconds.
     * @return the timeout
     */
    public long getTimeoutMillis() {
        return timeoutMillis;
    }

    /**
     * Sets the default call timeout in milliseconds.
     * @param timeoutMillis the timeout
     */
    public void setTimeoutMillis(long timeoutMillis) {
        if (timeoutMillis > 0) {
            this.timeoutMillis = timeoutMillis;
        }
    }

    /**
     * Returns the default retry count (excluding the initial attempt).
     * @return the retry count
     */
    public int getRetries() {
        return retries;
    }

    /**
     * Sets the default retry count.
     * @param retries the retry count
     */
    public void setRetries(int retries) {
        if (retries >= 0) {
            this.retries = retries;
        }
    }

    /**
     * Returns the delay between retry attempts in milliseconds.
     * @return the delay
     */
    public long getRetryDelayMillis() {
        return retryDelayMillis;
    }

    /**
     * Sets the delay between retry attempts in milliseconds.
     * @param retryDelayMillis the delay
     */
    public void setRetryDelayMillis(long retryDelayMillis) {
        if (retryDelayMillis >= 0) {
            this.retryDelayMillis = retryDelayMillis;
        }
    }

    /**
     * Returns the failure categories eligible for retries.
     * @return an unmodifiable set of categories
     */
    public Set<String> getRetryOn() {
        return Collections.unmodifiableSet(retryOn);
    }

    /**
     * Sets the failure categories eligible for retries.
     * @param retryOn the categories
     */
    public void setRetryOn(Set<String> retryOn) {
        this.retryOn = retryOn == null
                ? new LinkedHashSet<>() : new LinkedHashSet<>(retryOn);
    }

    /**
     * Returns whether ThreadValue metadata propagation is enabled.
     * @return {@code true} when enabled
     */
    public boolean isPropagationEnabled() {
        return propagationEnabled;
    }

    /**
     * Sets whether ThreadValue metadata propagation is enabled.
     * @param propagationEnabled the flag
     */
    public void setPropagationEnabled(boolean propagationEnabled) {
        this.propagationEnabled = propagationEnabled;
    }

    /**
     * Returns the prefix used for metadata keys on the wire.
     * @return the prefix
     */
    public String getPropagationPrefix() {
        return propagationPrefix;
    }

    /**
     * Sets the prefix used for metadata keys on the wire.
     * @param propagationPrefix the prefix
     */
    public void setPropagationPrefix(String propagationPrefix) {
        if (propagationPrefix != null && !propagationPrefix.trim().isEmpty()) {
            this.propagationPrefix = propagationPrefix.trim();
        }
    }

    @Override
    public String toString() {
        return "RpcConfiguration{enabled=" + enabled
                + ", timeoutMillis=" + timeoutMillis
                + ", retries=" + retries
                + ", retryDelayMillis=" + retryDelayMillis
                + ", retryOn=" + retryOn
                + ", propagationEnabled=" + propagationEnabled
                + ", propagationPrefix='" + propagationPrefix + "'}";
    }
}
