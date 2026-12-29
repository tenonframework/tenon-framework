package org.tenonframework.plugin;

import java.util.List;

/**
 * Host integration hook that maps controllers registered by plugins to the host's request
 * routing layer. The plugin framework itself has no web dependency; applications bind this hook
 * to their server implementation.
 *
 * <p>The methods must be idempotent per plugin id: {@link #unregister(String)} is invoked when
 * a plugin is unloaded and also when a failed startup is rolled back.</p>
 *
 * @author Tang
 */
public interface PluginControllerRegistrar {

    /**
     * Registers controllers owned by the given plugin.
     * @param pluginId the plugin id owning the controllers
     * @param controllers the controller instances to expose
     */
    void register(String pluginId, List<Object> controllers);

    /**
     * Removes all routes previously registered for the given plugin.
     * @param pluginId the plugin id
     */
    void unregister(String pluginId);
}
