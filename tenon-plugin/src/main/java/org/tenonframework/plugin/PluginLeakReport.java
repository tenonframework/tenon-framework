package org.tenonframework.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Report produced after unloading a plugin. It lists cleanup failures and threads that were
 * still alive when the plugin stopped; both indicate that the plugin class loader may not be
 * reclaimed by the garbage collector until those resources are released.
 *
 * @author Tang
 */
public final class PluginLeakReport {

    private final String pluginId;
    private final List<String> threads;
    private final List<String> failedCleanups;
    private final List<String> deregisteredDrivers;

    /**
     * Creates a leak report.
     * @param pluginId the unloaded plugin id
     * @param threads names of threads still associated with the plugin class loader
     * @param failedCleanups descriptions of cleanup failures
     * @param deregisteredDrivers class names of JDBC drivers deregistered during unload
     */
    public PluginLeakReport(String pluginId, List<String> threads, List<String> failedCleanups,
                            List<String> deregisteredDrivers) {
        this.pluginId = pluginId;
        this.threads = threads == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(threads));
        this.failedCleanups = failedCleanups == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(failedCleanups));
        this.deregisteredDrivers = deregisteredDrivers == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(deregisteredDrivers));
    }

    /**
     * Returns the unloaded plugin id.
     * @return the plugin id
     */
    public String getPluginId() {
        return pluginId;
    }

    /**
     * Returns the names of threads that were still alive and referenced the plugin class loader
     * when the plugin was unloaded.
     * @return the thread names, never {@code null}
     */
    public List<String> getThreads() {
        return threads;
    }

    /**
     * Returns descriptions of cleanups (including {@code stop()}) that failed while unloading.
     * @return the failure descriptions, never {@code null}
     */
    public List<String> getFailedCleanups() {
        return failedCleanups;
    }

    /**
     * Returns the class names of JDBC drivers deregistered automatically during unload.
     * @return the driver class names, never {@code null}
     */
    public List<String> getDeregisteredDrivers() {
        return deregisteredDrivers;
    }

    /**
     * Returns whether the unload completed without leftover threads or cleanup failures.
     * @return {@code true} when no leak indicators were found
     */
    public boolean isClean() {
        return threads.isEmpty() && failedCleanups.isEmpty();
    }

    @Override
    public String toString() {
        return "PluginLeakReport{pluginId='" + pluginId + "', threads=" + threads
                + ", failedCleanups=" + failedCleanups
                + ", deregisteredDrivers=" + deregisteredDrivers + "}";
    }
}
