package org.tenonframework.server;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.Collectors;

/**
 * Discovers the active HTTP container provider through the Java {@link ServiceLoader} SPI.
 *
 * <p>Selection rules:</p>
 * <ol>
 *   <li>When {@link ServerOptions#serverName()} is set programmatically, that provider name is
 *       selected explicitly.</li>
 *   <li>Otherwise, when exactly one provider jar is present on the classpath, it is selected
 *       automatically — adding a different provider dependency is all that is needed to switch.</li>
 *   <li>Otherwise, {@code undertow} is selected by default when present among the discovered
 *       providers.</li>
 * </ol>
 *
 * @author Tang
 */
public final class ServerFactory {

    /** Provider name used as the default when multiple providers are on the classpath. */
    public static final String DEFAULT_PROVIDER = "undertow";

    private ServerFactory() {
    }

    /**
     * Discovers providers and creates the selected server.
     * @param options the resolved server options
     * @return a new server instance
     */
    public static Server create(ServerOptions options) {
        List<ServerProvider> providers = discover();
        if (providers.isEmpty()) {
            throw new IllegalStateException("No Tenon server provider found on the classpath. "
                    + "Add one of: tenon-server-undertow, tenon-server-tomcat");
        }
        String requested = options == null ? null : options.serverName();
        if (requested != null && !requested.trim().isEmpty()) {
            String name = requested.trim();
            return findProvider(providers, name).create(options);
        }
        if (providers.size() == 1) {
            return providers.get(0).create(options);
        }
        return providers.stream()
                .filter(provider -> DEFAULT_PROVIDER.equalsIgnoreCase(provider.name()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Multiple Tenon server providers found: "
                        + names(providers) + ", and no default '" + DEFAULT_PROVIDER
                        + "' provider available. Keep only one provider dependency or select "
                        + "one explicitly via ServerOptions.serverName()"))
                .create(options);
    }

    /**
     * Returns all providers discovered on the current classpath.
     * @return the provider list
     */
    public static List<ServerProvider> discover() {
        List<ServerProvider> providers = new ArrayList<>();
        for (ServerProvider provider : ServiceLoader.load(ServerProvider.class)) {
            providers.add(provider);
        }
        return providers;
    }

    private static ServerProvider findProvider(List<ServerProvider> providers, String name) {
        return providers.stream()
                .filter(provider -> provider.name().equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Unknown Tenon server '" + name
                        + "'. Available providers: " + names(providers)));
    }

    private static String names(List<ServerProvider> providers) {
        return providers.stream().map(ServerProvider::name).collect(Collectors.joining(", "));
    }
}
