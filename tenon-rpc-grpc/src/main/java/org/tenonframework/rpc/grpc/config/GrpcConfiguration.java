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
    private String serverExecutor = "virtual";
    private int serverExecutorThreads = 0;
    private String compression = "none";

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

    /**
     * Returns the server business executor mode: {@code virtual}, {@code fixed} or {@code direct}.
     * On Java 17 to 24, {@code virtual} falls back to a bounded fixed thread pool.
     * @return the executor mode
     */
    public String getServerExecutor() {
        return serverExecutor;
    }

    /**
     * Sets the server business executor mode.
     * @param serverExecutor {@code virtual}, {@code fixed} or {@code direct}
     */
    public void setServerExecutor(String serverExecutor) {
        if (serverExecutor == null) {
            return;
        }
        String value = serverExecutor.trim().toLowerCase(java.util.Locale.ROOT);
        if ("virtual".equals(value) || "fixed".equals(value) || "direct".equals(value)) {
            this.serverExecutor = value;
        }
    }

    /**
     * Returns the maximum business thread count for the {@code fixed} executor mode.
     * Zero means {@code max(16, availableProcessors * 2)}.
     * @return the thread count, or zero for auto-sizing
     */
    public int getServerExecutorThreads() {
        return serverExecutorThreads;
    }

    /**
     * Sets the maximum business thread count for the {@code fixed} executor mode.
     * @param serverExecutorThreads the thread count, or zero for auto-sizing
     */
    public void setServerExecutorThreads(int serverExecutorThreads) {
        if (serverExecutorThreads >= 0) {
            this.serverExecutorThreads = serverExecutorThreads;
        }
    }

    /**
     * Returns the message compression mode: {@code none} or {@code gzip}.
     * @return the compression mode
     */
    public String getCompression() {
        return compression;
    }

    /**
     * Sets the message compression mode.
     * @param compression {@code none} or {@code gzip}
     */
    public void setCompression(String compression) {
        if (compression == null) {
            return;
        }
        String value = compression.trim().toLowerCase(java.util.Locale.ROOT);
        if ("none".equals(value) || "gzip".equals(value)) {
            this.compression = value;
        }
    }

    /**
     * Returns whether gzip message compression is enabled.
     * @return {@code true} when compression is {@code gzip}
     */
    public boolean isGzipEnabled() {
        return "gzip".equals(compression);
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
                + ", shutdownTimeoutSeconds=" + shutdownTimeoutSeconds
                + ", serverExecutor='" + serverExecutor + "'"
                + ", serverExecutorThreads=" + serverExecutorThreads
                + ", compression='" + compression + "'" + '}';
    }
}
