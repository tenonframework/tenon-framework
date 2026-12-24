package org.tenonframework.rpc.grpc.config;

/**
 * Settings for the gRPC transport and embedded gRPC server under {@code rpc.grpc}.
 *
 * @author Tang
 */
public final class GrpcConfiguration {

    private boolean enabled = true;
    private boolean serverEnabled = true;
    private String serverHost = "0.0.0.0";
    private int serverPort = 50051;
    private String clientTarget = "localhost:50051";
    private String advertiseHost = "";
    private boolean registryEnabled = true;
    private boolean discoveryEnabled = true;
    private int maxInboundMessageSize = 4 * 1024 * 1024;
    private boolean useTls = false;
    private int shutdownTimeoutSeconds = 5;

    /**
     * Returns whether gRPC support is enabled.
     * @return {@code true} when enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether gRPC support is enabled.
     * @param enabled the flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns whether the embedded gRPC server is started.
     * @return {@code true} when enabled
     */
    public boolean isServerEnabled() {
        return serverEnabled;
    }

    /**
     * Sets whether the embedded gRPC server is started.
     * @param serverEnabled the flag
     */
    public void setServerEnabled(boolean serverEnabled) {
        this.serverEnabled = serverEnabled;
    }

    /**
     * Returns the server bind host.
     * @return the host
     */
    public String getServerHost() {
        return serverHost;
    }

    /**
     * Sets the server bind host.
     * @param serverHost the host
     */
    public void setServerHost(String serverHost) {
        if (serverHost != null && !serverHost.trim().isEmpty()) {
            this.serverHost = serverHost.trim();
        }
    }

    /**
     * Returns the server port.
     * @return the port
     */
    public int getServerPort() {
        return serverPort;
    }

    /**
     * Sets the server port.
     * @param serverPort the port
     */
    public void setServerPort(int serverPort) {
        if (serverPort > 0 && serverPort <= 65535) {
            this.serverPort = serverPort;
        }
    }

    /**
     * Returns the client target URI accepted by {@code ManagedChannelBuilder.forTarget}.
     * @return the target
     */
    public String getClientTarget() {
        return clientTarget;
    }

    /**
     * Sets the client target URI.
     * @param clientTarget the target
     */
    public void setClientTarget(String clientTarget) {
        if (clientTarget != null && !clientTarget.trim().isEmpty()) {
            this.clientTarget = clientTarget.trim();
        }
    }

    /**
     * Returns the host advertised to the registry when registering the embedded server.
     * An empty value means auto-detect a non-loopback local address.
     * @return the advertise host
     */
    public String getAdvertiseHost() {
        return advertiseHost;
    }

    /**
     * Sets the host advertised to the registry.
     * @param advertiseHost the host, or empty for auto-detection
     */
    public void setAdvertiseHost(String advertiseHost) {
        this.advertiseHost = advertiseHost == null ? "" : advertiseHost.trim();
    }

    /**
     * Returns whether discovered services are registered when a {@code ServiceRegistry} is bound.
     * @return {@code true} when enabled
     */
    public boolean isRegistryEnabled() {
        return registryEnabled;
    }

    /**
     * Sets whether discovered services are registered.
     * @param registryEnabled the flag
     */
    public void setRegistryEnabled(boolean registryEnabled) {
        this.registryEnabled = registryEnabled;
    }

    /**
     * Returns whether client calls resolve targets through a bound {@code ServiceRegistry}.
     * @return {@code true} when enabled
     */
    public boolean isDiscoveryEnabled() {
        return discoveryEnabled;
    }

    /**
     * Sets whether client calls use service discovery.
     * @param discoveryEnabled the flag
     */
    public void setDiscoveryEnabled(boolean discoveryEnabled) {
        this.discoveryEnabled = discoveryEnabled;
    }

    /**
     * Returns the maximum inbound message size in bytes.
     * @return the size
     */
    public int getMaxInboundMessageSize() {
        return maxInboundMessageSize;
    }

    /**
     * Sets the maximum inbound message size in bytes.
     * @param maxInboundMessageSize the size
     */
    public void setMaxInboundMessageSize(int maxInboundMessageSize) {
        if (maxInboundMessageSize > 0) {
            this.maxInboundMessageSize = maxInboundMessageSize;
        }
    }

    /**
     * Returns whether TLS is used for client channels.
     * @return {@code true} when TLS is enabled
     */
    public boolean isUseTls() {
        return useTls;
    }

    /**
     * Sets whether TLS is used for client channels.
     * @param useTls the flag
     */
    public void setUseTls(boolean useTls) {
        this.useTls = useTls;
    }

    /**
     * Returns the graceful shutdown timeout in seconds.
     * @return the timeout
     */
    public int getShutdownTimeoutSeconds() {
        return shutdownTimeoutSeconds;
    }

    /**
     * Sets the graceful shutdown timeout in seconds.
     * @param shutdownTimeoutSeconds the timeout
     */
    public void setShutdownTimeoutSeconds(int shutdownTimeoutSeconds) {
        if (shutdownTimeoutSeconds >= 0) {
            this.shutdownTimeoutSeconds = shutdownTimeoutSeconds;
        }
    }

    @Override
    public String toString() {
        return "GrpcConfiguration{enabled=" + enabled
                + ", serverEnabled=" + serverEnabled
                + ", serverHost='" + serverHost + "'"
                + ", serverPort=" + serverPort
                + ", clientTarget='" + clientTarget + "'"
                + ", advertiseHost='" + advertiseHost + "'"
                + ", registryEnabled=" + registryEnabled
                + ", discoveryEnabled=" + discoveryEnabled
                + ", maxInboundMessageSize=" + maxInboundMessageSize
                + ", useTls=" + useTls
                + ", shutdownTimeoutSeconds=" + shutdownTimeoutSeconds + '}';
    }
}
