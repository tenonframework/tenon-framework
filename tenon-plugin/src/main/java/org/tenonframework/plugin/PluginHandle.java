package org.tenonframework.plugin;

import java.nio.file.Path;

/**
 * Internal runtime record of one loaded plugin.
 *
 * @author Tang
 */
final class PluginHandle {

    private final PluginDescriptor descriptor;
    private final TenonPlugin plugin;
    private final PluginContext context;
    private final PluginClassLoader classLoader;
    private final long loadedAtMillis;
    private volatile PluginState state = PluginState.LOADED;
    private int inFlight;

    PluginHandle(PluginDescriptor descriptor, TenonPlugin plugin, PluginContext context,
                 PluginClassLoader classLoader) {
        this.descriptor = descriptor;
        this.plugin = plugin;
        this.context = context;
        this.classLoader = classLoader;
        this.loadedAtMillis = System.currentTimeMillis();
    }

    PluginDescriptor descriptor() {
        return descriptor;
    }

    TenonPlugin plugin() {
        return plugin;
    }

    PluginContext context() {
        return context;
    }

    PluginClassLoader classLoader() {
        return classLoader;
    }

    Path source() {
        return descriptor.source();
    }

    PluginState state() {
        return state;
    }

    void markRunning() {
        state = PluginState.RUNNING;
    }

    void markStopped() {
        state = PluginState.STOPPED;
    }

    void markUnloaded() {
        state = PluginState.UNLOADED;
    }

    void markFailed() {
        state = PluginState.FAILED;
    }

    /**
     * Enters an invocation if the plugin is running. Must be paired with {@link #exitCall()}.
     * @throws PluginException when the plugin is not running
     */
    synchronized void enterCall() {
        if (state != PluginState.RUNNING) {
            throw new PluginException("Plugin '" + descriptor.id() + "' is not running (state="
                    + state + ")");
        }
        inFlight++;
    }

    synchronized void exitCall() {
        inFlight--;
        if (inFlight <= 0) {
            inFlight = 0;
            notifyAll();
        }
    }

    synchronized int inFlight() {
        return inFlight;
    }

    /**
     * Transitions to {@code STOPPING} and waits for in-flight calls to finish. On timeout the
     * state is restored to {@code RUNNING} and an exception is thrown, leaving the plugin usable.
     */
    synchronized void beginStop(long timeoutMillis) {
        if (state != PluginState.RUNNING) {
            throw new PluginException("Plugin '" + descriptor.id() + "' is not running (state="
                    + state + ")");
        }
        state = PluginState.STOPPING;
        long deadline = System.nanoTime()
                + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(Math.max(0L, timeoutMillis));
        while (inFlight > 0) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                state = PluginState.RUNNING;
                throw new PluginException("Timed out waiting for " + inFlight
                        + " in-flight call(s) of plugin '" + descriptor.id() + "' to finish");
            }
            try {
                wait(Math.max(1L, java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(remaining)));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                state = PluginState.RUNNING;
                throw new PluginException("Interrupted while waiting for in-flight calls of plugin '"
                        + descriptor.id() + "'");
            }
        }
    }

    PluginInfo toInfo() {
        return new PluginInfo(descriptor.id(), descriptor.version(), descriptor.description(),
                state, source().toString(), plugin.getClass().getName(),
                classLoader.getClass().getName(), context.controllerCount(), loadedAtMillis);
    }

}
