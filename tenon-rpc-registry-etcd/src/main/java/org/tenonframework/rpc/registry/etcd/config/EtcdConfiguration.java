package org.tenonframework.rpc.registry.etcd.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Settings for the etcd service registry under {@code rpc.etcd}.
 *
 * @author Tang
 */
public final class EtcdConfiguration {

    private boolean enabled = true;
    private Set<String> endpoints = new LinkedHashSet<>(Collections.singletonList("http://127.0.0.1:2379"));
    private String prefix = "/tenon/rpc";
    private long ttlSeconds = 15;
    private long connectTimeoutMillis = 3000;
    private long refreshIntervalSeconds = 5;
    private String user = "";
    private String password = "";

    /**
     * Returns whether the etcd registry is enabled.
     * @return {@code true} when enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether the etcd registry is enabled.
     * @param enabled the flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the etcd client endpoints.
     * @return an unmodifiable set of endpoints
     */
    public Set<String> getEndpoints() {
        return Collections.unmodifiableSet(endpoints);
    }

    /**
     * Sets the etcd client endpoints.
     * @param endpoints the endpoints
     */
    public void setEndpoints(Set<String> endpoints) {
        if (endpoints != null && !endpoints.isEmpty()) {
            this.endpoints = new LinkedHashSet<>(endpoints);
        }
    }

    /**
     * Sets the etcd client endpoints from an array.
     * @param endpoints the endpoints
     */
    public void setEndpoints(String[] endpoints) {
        if (endpoints != null && endpoints.length > 0) {
            this.endpoints = new LinkedHashSet<>(Arrays.asList(endpoints));
        }
    }

    /**
     * Returns the key prefix used for service entries.
     * @return the prefix
     */
    public String getPrefix() {
        return prefix;
    }

    /**
     * Sets the key prefix used for service entries.
     * @param prefix the prefix
     */
    public void setPrefix(String prefix) {
        if (prefix != null && !prefix.trim().isEmpty()) {
            String trimmed = prefix.trim();
            this.prefix = trimmed.startsWith("/") ? trimmed : "/" + trimmed;
            while (this.prefix.endsWith("/")) {
                this.prefix = this.prefix.substring(0, this.prefix.length() - 1);
            }
        }
    }

    /**
     * Returns the lease TTL in seconds.
     * @return the TTL
     */
    public long getTtlSeconds() {
        return ttlSeconds;
    }

    /**
     * Sets the lease TTL in seconds.
     * @param ttlSeconds the TTL
     */
    public void setTtlSeconds(long ttlSeconds) {
        if (ttlSeconds >= 1) {
            this.ttlSeconds = ttlSeconds;
        }
    }

    /**
     * Returns the connection timeout in milliseconds.
     * @return the timeout
     */
    public long getConnectTimeoutMillis() {
        return connectTimeoutMillis;
    }

    /**
     * Sets the connection timeout in milliseconds.
     * @param connectTimeoutMillis the timeout
     */
    public void setConnectTimeoutMillis(long connectTimeoutMillis) {
        if (connectTimeoutMillis >= 1) {
            this.connectTimeoutMillis = connectTimeoutMillis;
        }
    }

    /**
     * Returns the periodic cache refresh interval in seconds.
     * @return the interval
     */
    public long getRefreshIntervalSeconds() {
        return refreshIntervalSeconds;
    }

    /**
     * Sets the periodic cache refresh interval in seconds.
     * @param refreshIntervalSeconds the interval
     */
    public void setRefreshIntervalSeconds(long refreshIntervalSeconds) {
        if (refreshIntervalSeconds >= 1) {
            this.refreshIntervalSeconds = refreshIntervalSeconds;
        }
    }

    /**
     * Returns the optional etcd username.
     * @return the username
     */
    public String getUser() {
        return user;
    }

    /**
     * Sets the optional etcd username.
     * @param user the username
     */
    public void setUser(String user) {
        this.user = user == null ? "" : user.trim();
    }

    /**
     * Returns the optional etcd password.
     * @return the password
     */
    public String getPassword() {
        return password;
    }

    /**
     * Sets the optional etcd password.
     * @param password the password
     */
    public void setPassword(String password) {
        this.password = password == null ? "" : password.trim();
    }

    @Override
    public String toString() {
        return "EtcdConfiguration{enabled=" + enabled
                + ", endpoints=" + endpoints
                + ", prefix='" + prefix + "'"
                + ", ttlSeconds=" + ttlSeconds
                + ", connectTimeoutMillis=" + connectTimeoutMillis
                + ", refreshIntervalSeconds=" + refreshIntervalSeconds + '}';
    }
}
