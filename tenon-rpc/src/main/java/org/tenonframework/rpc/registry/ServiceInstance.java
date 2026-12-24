package org.tenonframework.rpc.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Description of one registered RPC provider instance.
 *
 * <p>Instances are identified by {@code host:port} within a service name and may carry optional
 * group, version and arbitrary metadata used for filtering or diagnostics.</p>
 *
 * @author Tang
 */
public final class ServiceInstance {

    private final String service;
    private final String host;
    private final int port;
    private final String group;
    private final String version;
    private final Map<String, String> metadata;
    private final String id;

    private ServiceInstance(Builder builder) {
        if (builder.service == null || builder.service.trim().isEmpty()) {
            throw new IllegalArgumentException("Service name must not be empty");
        }
        if (builder.host == null || builder.host.trim().isEmpty()) {
            throw new IllegalArgumentException("Host must not be empty");
        }
        if (builder.port <= 0 || builder.port > 65535) {
            throw new IllegalArgumentException("Invalid port: " + builder.port);
        }
        this.service = builder.service.trim();
        this.host = builder.host.trim();
        this.port = builder.port;
        this.group = builder.group == null ? "" : builder.group.trim();
        this.version = builder.version == null ? "" : builder.version.trim();
        this.metadata = Collections.unmodifiableMap(new LinkedHashMap<>(builder.metadata));
        this.id = this.host + ":" + this.port;
    }

    /**
     * Creates a new fluent builder.
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the remote service name.
     * @return the service name
     */
    public String service() {
        return service;
    }

    /**
     * Returns the advertised host.
     * @return the host
     */
    public String host() {
        return host;
    }

    /**
     * Returns the advertised port.
     * @return the port
     */
    public int port() {
        return port;
    }

    /**
     * Returns the optional service group.
     * @return the group, or an empty string
     */
    public String group() {
        return group;
    }

    /**
     * Returns the optional service version.
     * @return the version, or an empty string
     */
    public String version() {
        return version;
    }

    /**
     * Returns the instance metadata.
     * @return an unmodifiable map
     */
    public Map<String, String> metadata() {
        return metadata;
    }

    /**
     * Returns the unique instance identifier within a service ({@code host:port}).
     * @return the instance id
     */
    public String id() {
        return id;
    }

    /**
     * Returns the transport address ({@code host:port}).
     * @return the address
     */
    public String address() {
        return id;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ServiceInstance)) {
            return false;
        }
        ServiceInstance that = (ServiceInstance) other;
        return port == that.port
                && service.equals(that.service)
                && host.equals(that.host)
                && group.equals(that.group)
                && version.equals(that.version);
    }

    @Override
    public int hashCode() {
        return Objects.hash(service, host, port, group, version);
    }

    @Override
    public String toString() {
        return "ServiceInstance{" + service + " -> " + id
                + ", group='" + group + "', version='" + version + "'}";
    }

    /**
     * Fluent builder for {@link ServiceInstance}.
     *
     * @author Tang
     */
    public static final class Builder {

        private String service;
        private String host;
        private int port;
        private String group = "";
        private String version = "";
        private final Map<String, String> metadata = new LinkedHashMap<>();

        private Builder() {
        }

        /**
         * Sets the remote service name.
         * @param service the service name
         * @return this builder
         */
        public Builder service(String service) {
            this.service = service;
            return this;
        }

        /**
         * Sets the advertised host.
         * @param host the host
         * @return this builder
         */
        public Builder host(String host) {
            this.host = host;
            return this;
        }

        /**
         * Sets the advertised port.
         * @param port the port
         * @return this builder
         */
        public Builder port(int port) {
            this.port = port;
            return this;
        }

        /**
         * Sets the optional service group.
         * @param group the group
         * @return this builder
         */
        public Builder group(String group) {
            this.group = group;
            return this;
        }

        /**
         * Sets the optional service version.
         * @param version the version
         * @return this builder
         */
        public Builder version(String version) {
            this.version = version;
            return this;
        }

        /**
         * Adds one metadata entry.
         * @param key the key
         * @param value the value
         * @return this builder
         */
        public Builder metadata(String key, String value) {
            if (key != null && value != null) {
                this.metadata.put(key, value);
            }
            return this;
        }

        /**
         * Adds all metadata entries.
         * @param metadata the metadata
         * @return this builder
         */
        public Builder metadata(Map<String, String> metadata) {
            if (metadata != null) {
                this.metadata.putAll(metadata);
            }
            return this;
        }

        /**
         * Builds the instance.
         * @return the immutable instance
         */
        public ServiceInstance build() {
            return new ServiceInstance(this);
        }
    }
}
