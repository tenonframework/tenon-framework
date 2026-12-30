package org.tenonframework.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Plugin runtime configuration resolved from the top-level {@code plugin} section of
 * {@code config.yml}.
 *
 * @author Tang
 */
public final class PluginConfig {

    private boolean enabled = false;
    private String directory = "plugins";
    private boolean autoStart = true;
    private long unloadTimeoutMillis = 10_000L;
    private final List<String> childFirstPackages = new ArrayList<>();

    /**
     * Returns whether the plugin runtime is enabled. Disabled by default; applications must
     * opt in with {@code plugin.enabled: true} before any plugin jar can be loaded.
     * @return {@code true} when plugins may be loaded
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether the plugin runtime is enabled.
     * @param enabled the flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the directory scanned for plugin jars.
     * @return the directory, relative to the working directory unless absolute
     */
    public String getDirectory() {
        return directory;
    }

    /**
     * Sets the directory scanned for plugin jars.
     * @param directory the directory
     */
    public void setDirectory(String directory) {
        if (directory != null && !directory.trim().isEmpty()) {
            this.directory = directory.trim();
        }
    }

    /**
     * Returns whether jars already present in the plugin directory are loaded at startup.
     * @return {@code true} to load plugins at startup
     */
    public boolean isAutoStart() {
        return autoStart;
    }

    /**
     * Sets whether jars already present in the plugin directory are loaded at startup.
     * @param autoStart the flag
     */
    public void setAutoStart(boolean autoStart) {
        this.autoStart = autoStart;
    }

    /**
     * Returns how long unloading waits for in-flight plugin calls before failing.
     * @return the timeout in milliseconds
     */
    public long getUnloadTimeoutMillis() {
        return unloadTimeoutMillis;
    }

    /**
     * Sets how long unloading waits for in-flight plugin calls before failing.
     * @param unloadTimeoutMillis the timeout in milliseconds
     */
    public void setUnloadTimeoutMillis(long unloadTimeoutMillis) {
        if (unloadTimeoutMillis >= 0) {
            this.unloadTimeoutMillis = unloadTimeoutMillis;
        }
    }

    /**
     * Returns package prefixes that are loaded child-first from the plugin jar.
     * @return the immutable prefix list
     */
    public List<String> getChildFirstPackages() {
        return Collections.unmodifiableList(childFirstPackages);
    }

    /**
     * Adds package prefixes that are loaded child-first from the plugin jar.
     * @param prefixes the prefixes
     */
    public void setChildFirstPackages(List<String> prefixes) {
        childFirstPackages.clear();
        if (prefixes != null) {
            for (String prefix : prefixes) {
                if (prefix != null && !prefix.trim().isEmpty()) {
                    childFirstPackages.add(prefix.trim());
                }
            }
        }
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "PluginConfig{enabled=" + enabled + ", directory='" + directory
                + "', autoStart=" + autoStart + ", unloadTimeoutMillis=" + unloadTimeoutMillis
                + ", childFirstPackages=" + childFirstPackages + "}";
    }
}
