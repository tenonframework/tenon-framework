package org.tenonframework.plugin;

/**
 * Lifecycle state of a loaded plugin.
 *
 * @author Tang
 */
public enum PluginState {

    /** The plugin instance was created and its class loader is open, but startup has not begun. */
    LOADED,

    /** The plugin started successfully and can be invoked. */
    RUNNING,

    /** The plugin is being unloaded; new calls are rejected while in-flight calls drain. */
    STOPPING,

    /** The plugin stopped and its cleanups ran; references are being released. */
    STOPPED,

    /** The plugin was fully unloaded and its class loader closed. */
    UNLOADED,

    /** The plugin failed to load or start and was rolled back. */
    FAILED
}
