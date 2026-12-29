package com.example.mavenplugin.plugin;

/**
 * Host API implemented by the sample plugin.
 *
 * <p>The interface lives in the host application. Because plugin class loaders are parent-first
 * by default, the plugin links against this host copy of the interface, so the host can pass the
 * plugin instance to callers that depend only on {@code GreeterApi}.</p>
 *
 * @author Tang
 */
public interface GreeterApi {

    /**
     * Produces a greeting for the given name.
     * @param name the visitor name
     * @return the greeting text
     */
    String greet(String name);
}
