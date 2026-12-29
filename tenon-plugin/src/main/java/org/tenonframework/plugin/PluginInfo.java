package org.tenonframework.plugin;

/**
 * Read-only snapshot describing the current state of a loaded plugin.
 *
 * @param id the unique plugin identifier
 * @param version the plugin version
 * @param description a short human-readable description
 * @param state the current lifecycle state
 * @param source the jar file the plugin was loaded from
 * @param className the implementation class name
 * @param classLoader the class loader class name that loaded the plugin
 * @param controllerCount the number of controllers registered by the plugin
 * @param loadedAtMillis the epoch millisecond timestamp when the plugin was loaded
 * @author Tang
 */
public record PluginInfo(String id, String version, String description, PluginState state,
                         String source, String className, String classLoader,
                         int controllerCount, long loadedAtMillis) {
}
