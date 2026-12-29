package com.example.plugin;

import com.example.mavenplugin.plugin.GreeterApi;
import com.example.plugin.controller.GreeterController;
import org.tenonframework.plugin.PluginContext;
import org.tenonframework.plugin.TenonPlugin;

import java.util.concurrent.ExecutorService;

/**
 * Sample {@link TenonPlugin} packaged into a standalone jar and loaded at runtime.
 *
 * <p>The plugin jar contains only these classes, the {@code META-INF/services} descriptor and a
 * manifest declaring the plugin id and version. Host types ({@link TenonPlugin},
 * {@link GreeterApi}, JAX-RS annotations) are provided at compile time and resolved from the
 * host class loader at runtime, because plugin class loading is parent-first by default.</p>
 *
 * @author Tang
 */
public final class GreeterPlugin implements TenonPlugin, GreeterApi {

    private volatile PluginContext context;
    private volatile ExecutorService worker;

    /**
     * Creates the plugin instance; called through {@code ServiceLoader} when the jar is loaded.
     */
    public GreeterPlugin() {
    }

    @Override
    public String id() {
        return "greeter";
    }

    @Override
    public String version() {
        Package pkg = getClass().getPackage();
        String implementation = pkg == null ? null : pkg.getImplementationVersion();
        return implementation == null || implementation.isBlank() ? "1.0.0" : implementation;
    }

    @Override
    public String description() {
        return "Contributes a dynamic controller, a greeting API and managed resources";
    }

    @Override
    public void start(PluginContext context) {
        this.context = context;
        final ExecutorService executor = context.newExecutor("worker", 1);
        this.worker = executor;
        context.registerCleanup(new AutoCloseable() {
            @Override
            public void close() {
                // Plugin-owned resources such as clients or pooled connections go here.
                executor.shutdownNow();
            }
        });
        context.registerController(new GreeterController(this));
    }

    @Override
    public void stop() {
        context = null;
        ExecutorService current = worker;
        worker = null;
        if (current != null) {
            current.shutdownNow();
        }
    }

    @Override
    public String greet(String name) {
        return "Hello, " + name + "! (from greeter-plugin v" + version()
                + ", loaded in an isolated PluginClassLoader)";
    }
}
