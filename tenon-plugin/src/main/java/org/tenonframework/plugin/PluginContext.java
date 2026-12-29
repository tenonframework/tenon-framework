package org.tenonframework.plugin;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Host capabilities and resources bound to a single plugin instance.
 *
 * <p>Everything a plugin needs to release on shutdown can be registered here: cleanups,
 * executors, managed threads, JDBC drivers and shutdown hooks. {@link PluginManager} runs them
 * when the plugin is unloaded (or rolled back after a failed start).</p>
 *
 * @author Tang
 */
public final class PluginContext {

    private final PluginDescriptor descriptor;
    private final PluginClassLoader classLoader;
    private final Function<Class<?>, Object> hostServices;
    private final PluginControllerRegistrar controllerRegistrar;
    private final List<Object> controllers = new ArrayList<>();
    private final List<AutoCloseable> cleanups = new ArrayList<>();
    private final List<TrackedDriver> registeredDrivers = new ArrayList<>();
    private final List<Thread> shutdownHooks = new ArrayList<>();
    private final Set<Thread> managedThreads = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    PluginContext(PluginDescriptor descriptor, PluginClassLoader classLoader,
                  Function<Class<?>, Object> hostServices,
                  PluginControllerRegistrar controllerRegistrar) {
        this.descriptor = descriptor;
        this.classLoader = classLoader;
        this.hostServices = hostServices;
        this.controllerRegistrar = controllerRegistrar;
    }

    /**
     * Returns the descriptor of the owning plugin.
     * @return the plugin descriptor
     */
    public PluginDescriptor getDescriptor() {
        return descriptor;
    }

    /**
     * Returns the class loader that loads the plugin's classes.
     * @return the plugin class loader
     */
    public ClassLoader getClassLoader() {
        return classLoader;
    }

    /**
     * Looks up a service from the host application, for example an application bean provided
     * through the host service resolver configured on the {@link PluginManager}.
     * @param type the service type
     * @param <T> the service type
     * @return the resolved service
     * @throws PluginException when no host resolver is configured or the lookup fails
     */
    public <T> T getBean(Class<T> type) {
        if (type == null) {
            throw new PluginException("Service type must not be null");
        }
        if (hostServices == null) {
            throw new PluginException("No host service resolver is configured for plugin '"
                    + descriptor.id() + "'");
        }
        try {
            return type.cast(hostServices.apply(type));
        } catch (PluginException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new PluginException("Host service lookup failed for " + type.getName() + ": "
                    + e.getMessage(), e);
        }
    }

    /**
     * Registers a controller instance provided by this plugin with the host controller registrar
     * (for example dynamic JAX-RS routes on the HTTP server). When no registrar is configured the
     * controller is only recorded for informational purposes.
     * @param controller the controller instance
     * @throws PluginException when the plugin is stopping or the host rejects the controller
     */
    public void registerController(Object controller) {
        if (controller == null) {
            throw new PluginException("Controller must not be null");
        }
        ensureOpen("register a controller");
        if (controllerRegistrar != null) {
            try {
                controllerRegistrar.register(descriptor.id(), List.of(controller));
            } catch (RuntimeException e) {
                throw new PluginException("Controller registration failed for plugin '"
                        + descriptor.id() + "': " + e.getMessage(), e);
            }
        }
        synchronized (controllers) {
            controllers.add(controller);
        }
    }

    /**
     * Registers a cleanup action executed in reverse registration order when the plugin is
     * unloaded.
     * @param cleanup the cleanup to run
     */
    public void registerCleanup(AutoCloseable cleanup) {
        if (cleanup == null) {
            throw new PluginException("Cleanup must not be null");
        }
        ensureOpen("register a cleanup");
        synchronized (cleanups) {
            cleanups.add(cleanup);
        }
    }

    /**
     * Registers a runnable cleanup action executed in reverse registration order when the plugin
     * is unloaded.
     * @param action the action to run
     */
    public void onCleanup(Runnable action) {
        if (action == null) {
            throw new PluginException("Cleanup must not be null");
        }
        registerCleanup(action::run);
    }

    /**
     * Creates a thread factory whose threads carry the plugin class loader as context class
     * loader and are tracked by the plugin context. Daemon threads are created by default.
     * @param name the thread name prefix
     * @return the thread factory
     */
    public ThreadFactory newThreadFactory(String name) {
        return newThreadFactory(name, true);
    }

    /**
     * Creates a tracked thread factory whose threads carry the plugin class loader as context
     * class loader.
     * @param name the thread name prefix
     * @param daemon whether created threads are daemon threads
     * @return the thread factory
     */
    public ThreadFactory newThreadFactory(String name, boolean daemon) {
        ensureOpen("create a thread factory");
        String base = name == null || name.isBlank() ? "thread" : name.trim();
        String prefix = descriptor.id() + "-" + base + "-";
        AtomicInteger counter = new AtomicInteger();
        return runnable -> {
            if (closed) {
                throw new IllegalStateException("Plugin '" + descriptor.id() + "' is stopped");
            }
            Thread thread = new Thread(() -> {
                try {
                    runnable.run();
                } finally {
                    managedThreads.remove(Thread.currentThread());
                }
            }, prefix + counter.incrementAndGet());
            thread.setDaemon(daemon);
            thread.setContextClassLoader(classLoader);
            managedThreads.add(thread);
            return thread;
        };
    }

    /**
     * Creates a tracked cached thread pool backed by {@link #newThreadFactory(String)}. The
     * executor is shut down automatically when the plugin is unloaded.
     * @param name the thread name prefix
     * @return the managed executor
     */
    public ExecutorService newExecutor(String name) {
        ensureOpen("create an executor");
        ExecutorService executor = Executors.newCachedThreadPool(newThreadFactory(name));
        onCleanup(executor::shutdownNow);
        return executor;
    }

    /**
     * Creates a tracked fixed thread pool backed by {@link #newThreadFactory(String)}. The
     * executor is shut down automatically when the plugin is unloaded.
     * @param name the thread name prefix
     * @param threads the pool size; values below {@code 1} fall back to a cached pool
     * @return the managed executor
     */
    public ExecutorService newExecutor(String name, int threads) {
        ensureOpen("create an executor");
        if (threads < 1) {
            return newExecutor(name);
        }
        ExecutorService executor = Executors.newFixedThreadPool(threads, newThreadFactory(name));
        onCleanup(executor::shutdownNow);
        return executor;
    }

    /**
     * Registers a JVM shutdown hook that is removed when the plugin is unloaded.
     * @param name the hook thread name suffix
     * @param action the action to run on JVM shutdown
     */
    public void addShutdownHook(String name, Runnable action) {
        if (action == null) {
            throw new PluginException("Shutdown hook action must not be null");
        }
        ensureOpen("add a shutdown hook");
        String suffix = name == null || name.isBlank() ? "shutdown" : name.trim();
        Thread hook = new Thread(action, descriptor.id() + "-" + suffix);
        hook.setContextClassLoader(classLoader);
        Runtime.getRuntime().addShutdownHook(hook);
        synchronized (shutdownHooks) {
            shutdownHooks.add(hook);
        }
    }

    /**
     * Registers a JDBC driver that is deregistered from {@link DriverManager} automatically when
     * the plugin is unloaded. Drivers loaded only by the plugin class loader are not visible to
     * {@code DriverManager.getDrivers()} from the host, so register them through this method to
     * guarantee cleanup.
     * @param driver the driver instance
     */
    public void registerDriver(Driver driver) {
        if (driver == null) {
            throw new PluginException("Driver must not be null");
        }
        ensureOpen("register a JDBC driver");
        TrackedDriver tracked = new TrackedDriver(driver);
        try {
            DriverManager.registerDriver(tracked);
        } catch (SQLException e) {
            throw new PluginException("Failed to register JDBC driver: " + e.getMessage(), e);
        }
        synchronized (registeredDrivers) {
            registeredDrivers.add(tracked);
        }
    }

    /**
     * Runs the given callable with the plugin class loader installed as the thread context class
     * loader, restoring the previous loader afterwards.
     * @param action the action to execute
     * @param <T> the result type
     * @return the action result
     * @throws Exception any exception thrown by the action
     */
    public <T> T call(Callable<T> action) throws Exception {
        if (action == null) {
            throw new PluginException("Action must not be null");
        }
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(classLoader);
        try {
            return action.call();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    int controllerCount() {
        synchronized (controllers) {
            return controllers.size();
        }
    }

    List<String> managedThreadNames() {
        List<String> names = new ArrayList<>();
        for (Thread thread : managedThreads) {
            if (thread.isAlive()) {
                names.add(thread.getName());
            }
        }
        return names;
    }

    void interruptManagedThreads() {
        for (Thread thread : managedThreads) {
            if (thread.isAlive()) {
                thread.interrupt();
            }
        }
    }

    void clearManagedThreads() {
        managedThreads.clear();
    }

    void runCleanups(List<String> failures) {
        closed = true;
        List<AutoCloseable> snapshot;
        synchronized (cleanups) {
            snapshot = new ArrayList<>(cleanups);
            cleanups.clear();
        }
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            try {
                snapshot.get(i).close();
            } catch (Throwable t) {
                failures.add("cleanup: " + describe(t));
            }
        }
        synchronized (controllers) {
            controllers.clear();
        }
    }

    void removeShutdownHooks(List<String> failures) {
        List<Thread> snapshot;
        synchronized (shutdownHooks) {
            snapshot = new ArrayList<>(shutdownHooks);
            shutdownHooks.clear();
        }
        for (Thread hook : snapshot) {
            try {
                Runtime.getRuntime().removeShutdownHook(hook);
            } catch (IllegalStateException ignored) {
                // The JVM is already shutting down; hooks are no longer removable.
            } catch (Throwable t) {
                failures.add("shutdown hook '" + hook.getName() + "': " + describe(t));
            }
        }
    }

    void deregisterDrivers(List<String> failures, List<String> removed) {
        List<TrackedDriver> snapshot;
        synchronized (registeredDrivers) {
            snapshot = new ArrayList<>(registeredDrivers);
            registeredDrivers.clear();
        }
        for (TrackedDriver driver : snapshot) {
            try {
                DriverManager.deregisterDriver(driver);
                removed.add(driver.delegateClassName());
            } catch (SQLException | RuntimeException e) {
                failures.add("jdbc driver " + driver.delegateClassName() + ": " + e.getMessage());
            }
        }
    }

    private void ensureOpen(String action) {
        if (closed) {
            throw new PluginException("Plugin '" + descriptor.id() + "' is stopping; cannot "
                    + action);
        }
    }

    static String describe(Throwable t) {
        String message = t.getMessage();
        return t.getClass().getSimpleName() + (message == null || message.isEmpty()
                ? "" : ": " + message);
    }
}
