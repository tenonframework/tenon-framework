package org.tenonframework.rpc.grpc.config;

import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;

import java.util.Collections;
import java.util.Map;

/**
 * Loads gRPC settings from the {@code rpc.grpc} section of {@code config.yml}.
 *
 * <pre>
 * rpc:
 *   grpc:
 *     enabled: true
 *     server-enabled: true
 *     server-host: 127.0.0.1
 *     server-port: 50051
 *     client-target: localhost:50051
 *     advertise-host: ""
 *     registry-enabled: true
 *     discovery-enabled: true
 *     max-inbound-message-size: 4194304
 *     use-tls: false
 *     server-cert-chain-file: ""
 *     server-private-key-file: ""
 *     server-trust-cert-collection-file: ""
 *     server-auth-token: ""
 *     client-cert-chain-file: ""
 *     client-private-key-file: ""
 *     client-trust-cert-collection-file: ""
 *     shutdown-timeout-seconds: 5
 *     server-executor: virtual
 *     server-executor-threads: 0
 *     compression: none
 * </pre>
 *
 * @author Tang
 */
public final class GrpcConfigLoader {

    private static final Log LOG = LogFactory.getLog(GrpcConfigLoader.class);
    private static final String KEY_RPC = "rpc";
    private static final String KEY_GRPC = "grpc";

    private GrpcConfigLoader() {
    }

    /**
     * Loads gRPC configuration from the merged application configuration.
     * @return the resolved configuration
     */
    public static GrpcConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds gRPC configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static GrpcConfiguration load(Map<String, Object> loaded) {
        if (loaded.isEmpty()) {
            LOG.warn("config.yml not found; gRPC will use default settings");
            return new GrpcConfiguration();
        }
        try {
            Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
            return from(sectionOf(root, KEY_RPC));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse gRPC settings from config.yml", e);
        }
    }

    /**
     * Applies a resolved {@code rpc} section (or a direct {@code rpc.grpc} section) onto a fresh
     * configuration. Exposed for tests and callers already holding a resolved configuration map.
     * @param rpcOrGrpcSection the resolved map
     * @return the configuration
     */
    public static GrpcConfiguration from(Map<?, ?> rpcOrGrpcSection) {
        GrpcConfiguration config = new GrpcConfiguration();
        if (rpcOrGrpcSection == null || rpcOrGrpcSection.isEmpty()) {
            return config;
        }
        Map<?, ?> section = rpcOrGrpcSection.containsKey(KEY_GRPC)
                ? sectionOf(rpcOrGrpcSection, KEY_GRPC) : rpcOrGrpcSection;
        Boolean enabled = readBoolean(section, "enabled", "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        Boolean serverEnabled = readBoolean(section, "server-enabled", "serverEnabled");
        if (serverEnabled != null) {
            config.setServerEnabled(serverEnabled);
        }
        String host = readString(section, "server-host", "serverHost");
        if (host != null) {
            config.setServerHost(host);
        }
        Integer port = readInt(section, "server-port", "serverPort");
        if (port != null) {
            config.setServerPort(port);
        }
        String target = readString(section, "client-target", "clientTarget");
        if (target != null) {
            config.setClientTarget(target);
        }
        String advertiseHost = readString(section, "advertise-host", "advertiseHost");
        if (advertiseHost != null) {
            config.setAdvertiseHost(advertiseHost);
        }
        Boolean registryEnabled = readBoolean(section, "registry-enabled", "registryEnabled");
        if (registryEnabled != null) {
            config.setRegistryEnabled(registryEnabled);
        }
        Boolean discoveryEnabled = readBoolean(section, "discovery-enabled", "discoveryEnabled");
        if (discoveryEnabled != null) {
            config.setDiscoveryEnabled(discoveryEnabled);
        }
        Integer maxSize = readInt(section, "max-inbound-message-size", "maxInboundMessageSize");
        if (maxSize != null) {
            config.setMaxInboundMessageSize(maxSize);
        }
        Boolean tls = readBoolean(section, "use-tls", "useTls");
        if (tls != null) {
            config.setUseTls(tls);
        }
        String serverCert = readString(section, "server-cert-chain-file", "serverCertChainFile");
        if (serverCert != null) {
            config.setServerCertChainFile(serverCert);
        }
        String serverKey = readString(section, "server-private-key-file", "serverPrivateKeyFile");
        if (serverKey != null) {
            config.setServerPrivateKeyFile(serverKey);
        }
        String serverTrust = readString(section, "server-trust-cert-collection-file",
                "serverTrustCertCollectionFile");
        if (serverTrust != null) {
            config.setServerTrustCertCollectionFile(serverTrust);
        }
        String serverToken = readString(section, "server-auth-token", "serverAuthToken");
        if (serverToken != null) {
            config.setServerAuthToken(serverToken);
        }
        String clientCert = readString(section, "client-cert-chain-file", "clientCertChainFile");
        if (clientCert != null) {
            config.setClientCertChainFile(clientCert);
        }
        String clientKey = readString(section, "client-private-key-file", "clientPrivateKeyFile");
        if (clientKey != null) {
            config.setClientPrivateKeyFile(clientKey);
        }
        String clientTrust = readString(section, "client-trust-cert-collection-file",
                "clientTrustCertCollectionFile");
        if (clientTrust != null) {
            config.setClientTrustCertCollectionFile(clientTrust);
        }
        Integer shutdown = readInt(section, "shutdown-timeout-seconds", "shutdownTimeoutSeconds");
        if (shutdown != null) {
            config.setShutdownTimeoutSeconds(shutdown);
        }
        String executor = readString(section, "server-executor", "serverExecutor");
        if (executor != null) {
            config.setServerExecutor(executor);
        }
        Integer executorThreads = readInt(section, "server-executor-threads", "serverExecutorThreads");
        if (executorThreads != null) {
            config.setServerExecutorThreads(executorThreads);
        }
        String compression = readString(section, "compression", "compression");
        if (compression != null) {
            config.setCompression(compression);
        }
        return config;
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static Object first(Map<?, ?> map, String kebab, String camel) {
        Object value = map.get(kebab);
        return value != null ? value : map.get(camel);
    }

    private static String readString(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        return value == null ? null : String.valueOf(value).trim();
    }

    private static Boolean readBoolean(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value != null) {
            String text = String.valueOf(value).trim();
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text)) {
                return false;
            }
            LOG.warn("Invalid boolean for '" + kebab + "': " + value);
        }
        return null;
    }

    private static Integer readInt(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            LOG.warn("Invalid number for '" + kebab + "': " + value);
            return null;
        }
    }
}
