package org.tenonframework.plugin;

/**
 * Lifecycle contract implemented by plugins that can be loaded, started, stopped and unloaded
 * by the {@link PluginManager} at runtime.
 *
 * <p>A plugin jar provides an implementation of this interface and registers it in
 * {@code META-INF/services/org.tenonframework.plugin.TenonPlugin}. The host application (and any
 * shared plugin API interfaces it defines) is visible to the plugin through parent-first class
 * loading, so an implementation can also implement host SPI interfaces and be cast to them.</p>
 *
 * @author Tang
 */
public interface TenonPlugin {

    /**
     * Returns the unique identifier of this plugin. It must be non-blank and unique among all
     * plugins loaded in the same {@link PluginManager}.
     * @return the plugin id
     */
    String id();

    /**
     * Returns the plugin version. A manifest attribute {@code Tenon-Plugin-Version} takes
     * precedence when present.
     * @return the plugin version
     */
    default String version() {
        return "1.0.0";
    }

    /**
     * Returns a short human-readable description of the plugin.
     * @return the description, never {@code null}
     */
    default String description() {
        return "";
    }

    /**
     * Starts the plugin and exposes host capabilities through the given context.
     * @param context the plugin context for this plugin instance
     * @throws Exception any failure that should abort loading and roll the plugin back
     */
    void start(PluginContext context) throws Exception;

    /**
     * Stops the plugin before its class loader is closed. Resources should be released here or
     * through cleanups registered on the {@link PluginContext}.
     * @throws Exception any failure while stopping; the unload continues and records the failure
     */
    default void stop() throws Exception {
    }
}
