package org.tenonframework.plugin;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Driver;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.stream.Stream;

/**
 * Loads, starts, unloads and reloads plugins, each in its own {@link PluginClassLoader}.
 *
 * <p>Loading is parent-first by default: plugin classes delegate to the host class loader
 * first so shared APIs keep a single {@link Class} identity, and classes bundled only in the
 * plugin jar are loaded by the plugin's own loader. Unloading transitions the plugin to
 * {@code STOPPING}, drains in-flight calls made through {@link #withPlugin(String, Function)},
 * removes routes through the configured {@link PluginControllerRegistrar}, runs {@code stop()}
 * and registered cleanups, deregisters tracked JDBC drivers, closes the class loader and drops
 * all references from the manager so the class loader can be reclaimed by the garbage
 * collector.</p>
 *
 * @author Tang
 */
public final class PluginManager {

    /** Version of the plugin API implemented by this module. */
    public static final String API_VERSION = "1.0";

    /** Manifest attribute declaring the plugin id. */
    public static final String MANIFEST_ID = "Tenon-Plugin-Id";

    /** Manifest attribute declaring the plugin version. */
    public static final String MANIFEST_VERSION = "Tenon-Plugin-Version";

    /** Manifest attribute declaring the minimal plugin API version required by the plugin. */
    public static final String MANIFEST_REQUIRES = "Tenon-Plugin-Requires";

    private static final Log LOG = LogFactory.getLog(PluginManager.class);
    private static final String PLUGIN_SERVICE_FILE = "META-INF/services/" + TenonPlugin.class.getName();

    private final Path pluginsDirectory;
    private final ClassLoader parentClassLoader;
    private final Function<Class<?>, Object> hostServices;
    private final PluginControllerRegistrar controllerRegistrar;
    private final Set<String> childFirstPackages;
    private final long unloadTimeoutMillis;
    private final ConcurrentHashMap<String, PluginHandle> handles = new ConcurrentHashMap<>();
    private final ReentrantLock lifecycleLock = new ReentrantLock();

    private PluginManager(Builder builder) {
        this.pluginsDirectory = builder.pluginsDirectory == null ? null
                : builder.pluginsDirectory.toAbsolutePath().normalize();
        ClassLoader parent = builder.parentClassLoader;
        if (parent == null) {
            parent = Thread.currentThread().getContextClassLoader();
        }
        if (parent == null) {
            parent = PluginManager.class.getClassLoader();
        }
        this.parentClassLoader = parent;
        this.hostServices = builder.hostServices;
        this.controllerRegistrar = builder.controllerRegistrar;
        this.childFirstPackages = Collections.unmodifiableSet(new LinkedHashSet<>(builder.childFirstPackages));
        this.unloadTimeoutMillis = Math.max(0L, builder.unloadTimeoutMillis);
    }

    /**
     * Creates a builder for a plugin manager.
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the configured plugins directory.
     * @return the plugins directory, or {@code null} when not configured
     */
    public Path getPluginsDirectory() {
        return pluginsDirectory;
    }

    /**
     * Returns the current in-flight call count of a plugin.
     * @param id the plugin id
     * @return the in-flight call count, or {@code 0} when the plugin is not loaded
     */
    public int inFlightCalls(String id) {
        PluginHandle handle = id == null ? null : handles.get(id);
        return handle == null ? 0 : handle.inFlight();
    }

    /**
     * Returns whether the plugin with the given id is currently running.
     * @param id the plugin id
     * @return {@code true} when the plugin is loaded and running
     */
    public boolean isRunning(String id) {
        PluginHandle handle = id == null ? null : handles.get(id);
        return handle != null && handle.state() == PluginState.RUNNING;
    }

    /**
     * Returns snapshots of all loaded plugins sorted by id.
     * @return the plugin infos, never {@code null}
     */
    public List<PluginInfo> list() {
        List<PluginInfo> result = new ArrayList<>();
        for (PluginHandle handle : handles.values()) {
            result.add(handle.toInfo());
        }
        result.sort(Comparator.comparing(PluginInfo::id));
        return result;
    }

    /**
     * Loads and starts a single plugin from a jar file.
     * @param jar the plugin jar path
     * @return the loaded plugin info
     * @throws PluginException when the jar is invalid, has no provider, duplicates an id or
     *         fails to start
     */
    public PluginInfo load(Path jar) {
        Path source = normalizeJar(jar);
        ManifestMeta meta = readManifest(source);
        if (meta.requires != null && !isCompatible(meta.requires)) {
            throw new PluginException("Plugin " + source + " requires Tenon plugin API "
                    + meta.requires + " but the running implementation is " + API_VERSION);
        }
        lifecycleLock.lock();
        try {
            String loaderTag = meta.id != null ? meta.id : source.getFileName().toString();
            PluginClassLoader loader;
            try {
                loader = new PluginClassLoader(loaderTag, new URL[]{source.toUri().toURL()},
                        parentClassLoader, childFirstPackages);
            } catch (IOException e) {
                throw new PluginException("Cannot open plugin jar: " + source, e);
            }
            TenonPlugin instance;
            try {
                instance = instantiate(loader, source);
            } catch (RuntimeException | Error e) {
                closeQuietly(loader);
                throw e;
            }
            PluginHandle handle = null;
            boolean registered = false;
            boolean rolledBack = false;
            try {
                String id = trimToNull(instance.id());
                if (id == null) {
                    throw new PluginException("Plugin id must not be blank in " + source);
                }
                if (meta.id != null && !meta.id.equals(id)) {
                    throw new PluginException("Plugin id '" + id + "' does not match manifest "
                            + MANIFEST_ID + " '" + meta.id + "' in " + source);
                }
                String version = meta.version != null ? meta.version : instance.version();
                String description = instance.description() == null ? "" : instance.description();
                PluginDescriptor descriptor = new PluginDescriptor(id, version, description, source);
                PluginContext context = new PluginContext(descriptor, loader, hostServices,
                        controllerRegistrar);
                handle = new PluginHandle(descriptor, instance, context, loader);
                if (handles.putIfAbsent(id, handle) != null) {
                    throw new PluginException("Plugin with id '" + id + "' is already loaded");
                }
                registered = true;
                try {
                    withContext(loader, () -> {
                        instance.start(context);
                        return null;
                    });
                    handle.markRunning();
                    LOG.info("Plugin started: " + id + " v" + version + " from " + source);
                    return handle.toInfo();
                } catch (Throwable t) {
                    handles.remove(id, handle);
                    registered = false;
                    rollbackFailedStart(handle, context, loader);
                    rolledBack = true;
                    if (t instanceof Error error) {
                        throw error;
                    }
                    if (t instanceof PluginException pluginException) {
                        throw pluginException;
                    }
                    throw new PluginException("Failed to start plugin '" + id + "': "
                            + PluginContext.describe(t), t);
                }
            } catch (RuntimeException | Error e) {
                if (!registered && !rolledBack) {
                    closeQuietly(loader);
                }
                throw e;
            }
        } finally {
            lifecycleLock.unlock();
        }
    }

    /**
     * Loads all {@code *.jar} files from the configured plugins directory in file name order.
     * Individual jar failures are logged and skipped.
     * @return the number of plugins loaded successfully
     */
    public int loadAll() {
        Path dir = pluginsDirectory;
        if (dir == null || !Files.isDirectory(dir)) {
            LOG.debug("Plugin directory not found: " + dir);
            return 0;
        }
        List<Path> jars;
        try (Stream<Path> stream = Files.list(dir)) {
            jars = stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        } catch (IOException e) {
            throw new PluginException("Cannot list plugin directory " + dir, e);
        }
        int loaded = 0;
        for (Path jar : jars) {
            try {
                load(jar);
                loaded++;
            } catch (RuntimeException | Error e) {
                LOG.error("Failed to load plugin jar " + jar + ": " + e.getMessage(), e);
            }
        }
        return loaded;
    }

    /**
     * Unloads a running plugin and returns a report of leftover threads and cleanup failures.
     * @param id the plugin id
     * @return the leak report
     * @throws PluginException when the plugin is unknown or does not drain within the configured
     *         timeout
     */
    public PluginLeakReport unload(String id) {
        String pluginId = trimToNull(id);
        if (pluginId == null) {
            throw new PluginException("Plugin id must not be blank");
        }
        lifecycleLock.lock();
        try {
            PluginHandle handle = handles.get(pluginId);
            if (handle == null) {
                throw new PluginException("Unknown plugin: " + pluginId);
            }
            return unloadHandle(handle);
        } finally {
            lifecycleLock.unlock();
        }
    }

    /**
     * Unloads and loads the plugin again from the same jar path, picking up a replaced jar.
     * @param id the plugin id
     * @return the reloaded plugin info
     * @throws PluginException when the plugin is unknown or the new jar fails to load
     */
    public PluginInfo reload(String id) {
        String pluginId = trimToNull(id);
        if (pluginId == null) {
            throw new PluginException("Plugin id must not be blank");
        }
        lifecycleLock.lock();
        try {
            PluginHandle handle = handles.get(pluginId);
            if (handle == null) {
                throw new PluginException("Unknown plugin: " + pluginId);
            }
            Path source = handle.source();
            unloadHandle(handle);
            return load(source);
        } finally {
            lifecycleLock.unlock();
        }
    }

    /**
     * Unloads all loaded plugins. Safe to call multiple times.
     */
    public void close() {
        List<String> ids;
        lifecycleLock.lock();
        try {
            ids = new ArrayList<>(handles.keySet());
        } finally {
            lifecycleLock.unlock();
        }
        for (String id : ids) {
            try {
                unload(id);
            } catch (RuntimeException e) {
                LOG.warn("Failed to unload plugin '" + id + "': " + e.getMessage(), e);
            }
        }
    }

    /**
     * Invokes a running plugin with the plugin class loader installed as the thread context
     * class loader. The invocation is counted as in flight so that {@link #unload(String)}
     * waits for it to finish before stopping the plugin.
     * @param id the plugin id
     * @param action the action receiving the plugin instance
     * @param <T> the result type
     * @return the action result
     * @throws PluginException when the plugin is unknown, not running or the action fails with
     *         a runtime exception
     */
    public <T> T withPlugin(String id, Function<TenonPlugin, T> action) {
        if (action == null) {
            throw new PluginException("Plugin action must not be null");
        }
        PluginHandle handle = id == null ? null : handles.get(id);
        if (handle == null) {
            throw new PluginException("Unknown plugin: " + id);
        }
        handle.enterCall();
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(handle.classLoader());
        try {
            return action.apply(handle.plugin());
        } finally {
            thread.setContextClassLoader(previous);
            handle.exitCall();
        }
    }

    private PluginLeakReport unloadHandle(PluginHandle handle) {
        PluginDescriptor descriptor = handle.descriptor();
        String id = descriptor.id();
        PluginClassLoader loader = handle.classLoader();
        PluginContext context = handle.context();
        List<String> failures = new ArrayList<>();
        List<String> drivers = new ArrayList<>();
        Set<String> threads = new LinkedHashSet<>();

        handle.beginStop(unloadTimeoutMillis);
        if (controllerRegistrar != null) {
            try {
                controllerRegistrar.unregister(id);
            } catch (Throwable t) {
                failures.add("controller unregister: " + PluginContext.describe(t));
            }
        }
        try {
            withContext(loader, () -> {
                handle.plugin().stop();
                return null;
            });
        } catch (Throwable t) {
            failures.add("stop(): " + PluginContext.describe(t));
            LOG.warn("Plugin stop failed for '" + id + "': " + PluginContext.describe(t), t);
        }
        context.runCleanups(failures);
        context.removeShutdownHooks(failures);
        context.deregisterDrivers(failures, drivers);
        deregisterVisibleDrivers(loader, drivers);
        context.interruptManagedThreads();
        threads.addAll(awaitSurvivingThreads(loader, context));
        context.clearManagedThreads();

        handle.markStopped();
        handles.remove(id, handle);
        handle.markUnloaded();
        closeQuietly(loader);

        PluginLeakReport report = new PluginLeakReport(id, new ArrayList<>(threads), failures,
                drivers);
        if (report.isClean()) {
            LOG.info("Plugin unloaded: " + id);
        } else {
            LOG.warn("Plugin unloaded with warnings: " + report);
        }
        return report;
    }

    private void rollbackFailedStart(PluginHandle handle, PluginContext context,
                                     PluginClassLoader loader) {
        String id = handle.descriptor().id();
        if (controllerRegistrar != null) {
            try {
                controllerRegistrar.unregister(id);
            } catch (RuntimeException e) {
                LOG.warn("Failed to unregister controllers while rolling back plugin '" + id
                        + "': " + e.getMessage());
            }
        }
        try {
            withContext(loader, () -> {
                handle.plugin().stop();
                return null;
            });
        } catch (Throwable ignored) {
            // Startup already failed; stop errors must not hide the original failure.
        }
        List<String> failures = new ArrayList<>();
        context.runCleanups(failures);
        context.removeShutdownHooks(failures);
        context.deregisterDrivers(failures, new ArrayList<>());
        context.interruptManagedThreads();
        context.clearManagedThreads();
        for (String failure : failures) {
            LOG.warn("Rollback cleanup warning for plugin '" + id + "': " + failure);
        }
        handle.markFailed();
        closeQuietly(loader);
    }

    private TenonPlugin instantiate(PluginClassLoader loader, Path source) {
        List<TenonPlugin> candidates = new ArrayList<>();
        try {
            ServiceLoader<TenonPlugin> serviceLoader = ServiceLoader.load(TenonPlugin.class, loader);
            for (TenonPlugin provider : serviceLoader) {
                if (provider.getClass().getClassLoader() == loader) {
                    candidates.add(provider);
                }
            }
        } catch (ServiceConfigurationError e) {
            throw new PluginException("Failed to load plugin provider from " + source + ": "
                    + e.getMessage(), e);
        }
        if (candidates.isEmpty()) {
            throw new PluginException("No TenonPlugin provider found in " + source
                    + " (expected " + PLUGIN_SERVICE_FILE + ")");
        }
        if (candidates.size() > 1) {
            throw new PluginException("Multiple TenonPlugin providers found in " + source
                    + "; package one plugin per jar");
        }
        return candidates.get(0);
    }

    private static Path normalizeJar(Path jar) {
        if (jar == null) {
            throw new PluginException("Plugin jar path must not be null");
        }
        Path source = jar.toAbsolutePath().normalize();
        if (!Files.isRegularFile(source)) {
            throw new PluginException("Plugin jar not found: " + source);
        }
        if (!source.getFileName().toString().endsWith(".jar")) {
            throw new PluginException("Plugin path is not a jar file: " + source);
        }
        return source;
    }

    private static ManifestMeta readManifest(Path source) {
        try (JarFile jarFile = new JarFile(source.toFile())) {
            Manifest manifest = jarFile.getManifest();
            if (manifest == null) {
                return new ManifestMeta(null, null, null);
            }
            Attributes attributes = manifest.getMainAttributes();
            return new ManifestMeta(trimToNull(attributes.getValue(MANIFEST_ID)),
                    trimToNull(attributes.getValue(MANIFEST_VERSION)),
                    trimToNull(attributes.getValue(MANIFEST_REQUIRES)));
        } catch (IOException e) {
            throw new PluginException("Cannot read plugin manifest: " + source, e);
        }
    }

    private static boolean isCompatible(String requires) {
        String trimmed = requires.trim();
        int dot = trimmed.indexOf('.');
        String majorText = dot < 0 ? trimmed : trimmed.substring(0, dot);
        try {
            int requiredMajor = Integer.parseInt(majorText);
            int supportedMajor = Integer.parseInt(API_VERSION.substring(0, API_VERSION.indexOf('.')));
            return requiredMajor <= supportedMajor;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static void deregisterVisibleDrivers(PluginClassLoader loader, List<String> drivers) {
        try {
            Enumeration<Driver> registered = DriverManager.getDrivers();
            while (registered.hasMoreElements()) {
                Driver driver = registered.nextElement();
                if (driver.getClass().getClassLoader() == loader) {
                    DriverManager.deregisterDriver(driver);
                    String name = driver.getClass().getName();
                    if (!drivers.contains(name)) {
                        drivers.add(name);
                    }
                }
            }
        } catch (Throwable ignored) {
            // Best effort: drivers loaded only by the plugin loader are not visible here and are
            // deregistered through PluginContext.registerDriver tracking instead.
        }
    }

    private static List<String> threadsReferencing(ClassLoader loader) {
        List<String> names = new ArrayList<>();
        Thread current = Thread.currentThread();
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (thread != current && thread.isAlive() && thread.getContextClassLoader() == loader) {
                names.add(thread.getName());
            }
        }
        return names;
    }

    /**
     * Waits briefly for threads that were just interrupted to finish, so that a plugin which
     * stops its executor cleanly is not reported as leaking a thread.
     */
    private static List<String> awaitSurvivingThreads(ClassLoader loader, PluginContext context) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(200L);
        Set<String> names = new LinkedHashSet<>();
        while (true) {
            names.clear();
            names.addAll(context.managedThreadNames());
            names.addAll(threadsReferencing(loader));
            if (names.isEmpty() || System.nanoTime() >= deadline) {
                return new ArrayList<>(names);
            }
            try {
                Thread.sleep(10L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new ArrayList<>(names);
            }
        }
    }

    private static <T> T withContext(ClassLoader loader, PluginCallable<T> action) throws Exception {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(loader);
        try {
            return action.call();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private static void closeQuietly(PluginClassLoader loader) {
        if (loader == null) {
            return;
        }
        try {
            loader.close();
        } catch (IOException e) {
            LOG.warn("Failed to close plugin class loader: " + e.getMessage());
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @FunctionalInterface
    private interface PluginCallable<T> {

        T call() throws Exception;
    }

    private static final class ManifestMeta {

        private final String id;
        private final String version;
        private final String requires;

        private ManifestMeta(String id, String version, String requires) {
            this.id = id;
            this.version = version;
            this.requires = requires;
        }
    }

    /**
     * Builder for {@link PluginManager}.
     *
     * @author Tang
     */
    public static final class Builder {

        private Path pluginsDirectory;
        private ClassLoader parentClassLoader;
        private Function<Class<?>, Object> hostServices;
        private PluginControllerRegistrar controllerRegistrar;
        private final Set<String> childFirstPackages = new LinkedHashSet<>();
        private long unloadTimeoutMillis = 10_000L;

        private Builder() {
        }

        /**
         * Sets the directory scanned by {@link PluginManager#loadAll()}.
         * @param directory the plugins directory
         * @return this builder
         */
        public Builder pluginsDirectory(Path directory) {
            this.pluginsDirectory = directory;
            return this;
        }

        /**
         * Sets the host class loader used as parent for every plugin class loader. Defaults to
         * the thread context class loader at build time, then the manager's own class loader.
         * @param classLoader the parent class loader
         * @return this builder
         */
        public Builder parentClassLoader(ClassLoader classLoader) {
            this.parentClassLoader = classLoader;
            return this;
        }

        /**
         * Sets the resolver backing {@link PluginContext#getBean(Class)}.
         * @param resolver maps a requested type to a host service instance
         * @return this builder
         */
        public Builder hostServices(Function<Class<?>, Object> resolver) {
            this.hostServices = resolver;
            return this;
        }

        /**
         * Sets the host hook receiving controllers registered by plugins.
         * @param registrar the controller registrar
         * @return this builder
         */
        public Builder controllerRegistrar(PluginControllerRegistrar registrar) {
            this.controllerRegistrar = registrar;
            return this;
        }

        /**
         * Adds package prefixes that must be loaded child-first from the plugin jar before the
         * host class loader is consulted.
         * @param prefixes the package prefixes
         * @return this builder
         */
        public Builder childFirstPackages(String... prefixes) {
            if (prefixes != null) {
                for (String prefix : prefixes) {
                    if (prefix != null && !prefix.isBlank()) {
                        this.childFirstPackages.add(prefix.trim());
                    }
                }
            }
            return this;
        }

        /**
         * Sets how long {@link PluginManager#unload(String)} waits for in-flight calls before
         * failing. Defaults to ten seconds.
         * @param millis the timeout in milliseconds
         * @return this builder
         */
        public Builder unloadTimeoutMillis(long millis) {
            this.unloadTimeoutMillis = millis;
            return this;
        }

        /**
         * Builds the plugin manager.
         * @return a new plugin manager
         */
        public PluginManager build() {
            return new PluginManager(this);
        }
    }
}
