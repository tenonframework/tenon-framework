package com.example.mavenplugin.controller;

import com.example.mavenplugin.plugin.GreeterApi;
import com.google.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.tenonframework.plugin.PluginException;
import org.tenonframework.plugin.PluginInfo;
import org.tenonframework.plugin.PluginLeakReport;
import org.tenonframework.plugin.PluginManager;
import org.tenonframework.web.mark.Controller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * HTTP endpoints for managing plugins at runtime through {@link PluginManager}.
 *
 * <p>Plugins are loaded into their own {@link org.tenonframework.plugin.PluginClassLoader}, can
 * contribute JAX-RS controllers at runtime, and can be unloaded or reloaded from a replaced jar
 * without restarting the application. Unloading returns a leak report listing any request-scoped
 * resources that outlived the plugin.</p>
 *
 * @author Tang
 */
@Controller
@Path("/api/plugins")
public class PluginController {

    @Inject
    private PluginManager plugins;

    /**
     * Lists the loaded plugins.
     * @return the manager state, including the configured plugin directory
     */
    @GET
    public Object list() {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> items = new ArrayList<>();
        for (PluginInfo info : plugins.list()) {
            items.add(describe(info));
        }
        result.put("directory", String.valueOf(plugins.getPluginsDirectory()));
        result.put("count", items.size());
        result.put("plugins", items);
        return result;
    }

    /**
     * Loads a plugin jar while the application is running.
     * @param jar absolute path to the plugin jar
     * @return the load result, or an {@code error} entry when loading fails
     */
    @POST
    @Path("/load")
    public Object load(@QueryParam("jar") String jar) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (jar == null || jar.isBlank()) {
            result.put("error", "Query parameter 'jar' is required");
            return result;
        }
        try {
            PluginInfo info = plugins.load(java.nio.file.Path.of(jar.trim()));
            result.put("plugin", describe(info));
            result.put("message", "Plugin loaded: " + info.id());
        } catch (RuntimeException e) {
            result.put("error", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return result;
    }

    /**
     * Unloads a plugin and reports leftover threads and cleanup failures.
     * @param id the plugin id
     * @return the leak report, or an {@code error} entry when unloading fails
     */
    @POST
    @Path("/{id}/unload")
    public Object unload(@PathParam("id") String id) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            PluginLeakReport report = plugins.unload(id);
            result.put("id", report.getPluginId());
            result.put("clean", report.isClean());
            result.put("threads", report.getThreads());
            result.put("failedCleanups", report.getFailedCleanups());
            result.put("deregisteredDrivers", report.getDeregisteredDrivers());
            result.put("message", "Plugin unloaded: " + id);
        } catch (RuntimeException e) {
            result.put("error", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return result;
    }

    /**
     * Unloads and loads a plugin again, picking up a replaced jar.
     * @param id the plugin id
     * @return the reloaded plugin info, or an {@code error} entry
     */
    @POST
    @Path("/{id}/reload")
    public Object reload(@PathParam("id") String id) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            PluginInfo info = plugins.reload(id);
            result.put("plugin", describe(info));
            result.put("message", "Plugin reloaded: " + id);
        } catch (RuntimeException e) {
            result.put("error", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return result;
    }

    /**
     * Invokes a plugin through the host API interface.
     * @param id the plugin id
     * @param name optional visitor name
     * @return the plugin greeting, or an {@code error} entry
     */
    @GET
    @Path("/{id}/greet")
    public Object greet(@PathParam("id") String id, @QueryParam("name") String name) {
        Map<String, Object> result = new LinkedHashMap<>();
        String visitor = name == null || name.isBlank() ? "Tenon" : name.trim();
        try {
            String message = plugins.withPlugin(id, plugin -> {
                if (plugin instanceof GreeterApi greeter) {
                    return greeter.greet(visitor);
                }
                throw new PluginException("Plugin '" + id + "' does not implement "
                        + GreeterApi.class.getSimpleName());
            });
            result.put("id", id);
            result.put("message", message);
            result.put("inFlightCalls", plugins.inFlightCalls(id));
        } catch (RuntimeException e) {
            result.put("error", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return result;
    }

    private static Map<String, Object> describe(PluginInfo info) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", info.id());
        item.put("version", info.version());
        item.put("description", info.description());
        item.put("state", info.state().name());
        item.put("source", String.valueOf(info.source()));
        item.put("class", info.className());
        item.put("classLoader", info.classLoader());
        item.put("controllers", info.controllerCount());
        item.put("loadedAt", info.loadedAtMillis());
        return item;
    }
}
