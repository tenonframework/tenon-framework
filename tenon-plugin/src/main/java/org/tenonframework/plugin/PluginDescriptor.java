package org.tenonframework.plugin;

import java.nio.file.Path;

/**
 * Immutable metadata describing a loaded plugin.
 *
 * @param id the unique plugin identifier
 * @param version the plugin version
 * @param description a short human-readable description
 * @param source the jar file the plugin was loaded from
 * @author Tang
 */
public record PluginDescriptor(String id, String version, String description, Path source) {
}
