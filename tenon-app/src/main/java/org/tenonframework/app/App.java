package org.tenonframework.app;

import org.tenonframework.context.AppContext;
import org.tenonframework.context.DefaultAppContext;
import org.tenonframework.context.env.StandardEnvironment;
import org.tenonframework.context.event.ApplicationEventMulticaster;
import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.ioc.bind.BeanDefinition;
import org.tenonframework.ioc.bind.ClassPathScanner;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.ioc.bind.TenonModule;
import org.tenonframework.ioc.bind.TenonModuleProvider;
import org.tenonframework.log.config.LoggingConfig;
import org.tenonframework.log.logback.LogbackConfigurator;
import org.tenonframework.plugin.PluginControllerRegistrar;
import org.tenonframework.plugin.PluginManager;
import org.tenonframework.server.Server;
import org.tenonframework.server.ServerFactory;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.web.route.DynamicRouteRegistry;

import java.lang.annotation.Annotation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Application bootstrap facade. Calling {@link #start(Class)} assembles the Tenon
 * container, reads {@code config.yml} and starts the embedded HTTP server.
 *
 * <p>Typical usage from an application main class:</p>
 * <pre>
 * public class Main {
 *     public static void main(String[] args) {
 *         App.start(Main.class, args);
 *     }
 * }
 * </pre>
 *
 * @author Tang
 */
public final class App {

    private static final Log LOG = LogFactory.getLog(App.class);

    /**
     * Prevents instantiation of this utility facade.
     */
    private App() {
    }

    /**
     * Starts the application without command line arguments.
     * @param mainClass the application entry class
     * @return the fully refreshed, read-only application context
     */
    public static AppContext start(Class<?> mainClass) {
        return start(mainClass, new String[0]);
    }

    /**
     * Starts the application using the package of the given class as the component scan root.
     * Main method arguments are registered as the highest-priority configuration property source.
     * @param mainClass the application entry class
     * @param args the main method arguments, may be {@code null}
     * @return the fully refreshed, read-only application context
     */
    public static AppContext start(Class<?> mainClass, String[] args) {
        if (mainClass == null) {
            throw new IllegalArgumentException("mainClass must not be null");
        }
        PlaceholderResolver.setCommandLineArguments(args);
        Map<String, Object> root = ConfigResources.load();
        Map<String, Object> previousRoot = ConfigResources.install(root);
        try {
            StartupConfig startup = new StartupConfig(ConfigLoader.load(root),
                    ConfigLoader.loadProperties(root), ConfigLoader.loadLogging(root));
            AppConfig config = startup.config();
            Map<String, Object> properties = startup.properties();
            configureLogging(startup.loggingConfig(), config.getName());
            String basePackage = resolveBasePackage(mainClass);

            LOG.info("Starting Tenon app '" + config.getName() + "' in [" + config.getEnv()
                    + "] mode, scanning package '" + basePackage + "'");

            ClassPathScanner scanner = new ClassPathScanner();
            Set<BeanDefinition> definitions = scanner.scan(basePackage);
            DynamicRouteRegistry routeRegistry = new DynamicRouteRegistry();
            AtomicReference<AppContext> contextRef = new AtomicReference<>();
            AtomicReference<Server> serverRef = new AtomicReference<>();
            PluginManager pluginManager = createPluginManager(
                    config.getPlugin(), contextRef, serverRef);
            List<com.google.inject.Module> modules = new ArrayList<>();
            modules.add(new TenonModule(properties, basePackage));
            modules.add(binder -> {
                binder.bind(DynamicRouteRegistry.class).toInstance(routeRegistry);
                if (pluginManager != null) {
                    binder.bind(PluginManager.class).toInstance(pluginManager);
                }
            });
            List<TenonModuleProvider> providers = discoverModuleProviders();
            for (TenonModuleProvider provider : providers) {
                modules.add(provider.getModule(new String[]{basePackage}));
            }
            GuiceBeanFactory beanFactory = new GuiceBeanFactory(
                    definitions, modules.toArray(new com.google.inject.Module[0]));

            StandardEnvironment environment = createEnvironment(config);
            DefaultAppContext context = new DefaultAppContext(
                    beanFactory, environment, new ApplicationEventMulticaster(), null);
            contextRef.set(context);
            context.refresh();

            try {
                ServerOptions.Builder options = ServerOptions.builder()
                        .port(config.getPort())
                        .appContext(context)
                        .webConfig(config.getWeb())
                        .serverConfig(config.getServerConfig())
                        .dynamicRouteRegistry(routeRegistry)
                        .websocketEndpoints(scanWebSocketEndpoints(
                                scanner.scanClasses(basePackage)));
                if (pluginManager != null) {
                    options.onShutdown(pluginManager::close);
                }
                Server server = ServerFactory.create(options.build());
                serverRef.set(server);
                if (pluginManager != null && config.getPlugin().isAutoStart()) {
                    int loaded = pluginManager.loadAll();
                    if (loaded > 0) {
                        LOG.info("Started " + loaded + " plugin(s) from "
                                + pluginManager.getPluginsDirectory());
                    }
                }
                server.start();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Tenon server interrupted", e);
            } catch (RuntimeException | Error e) {
                if (pluginManager != null) {
                    pluginManager.close();
                }
                throw e;
            }
            return context;
        } catch (RuntimeException | Error e) {
            ConfigResources.restore(previousRoot);
            throw e;
        }
    }

    /**
     * Resolves the application, property and logging configuration from a single load of the
     * active configuration sources, avoiding repeated YAML parsing and duplicate load logs.
     * @return the resolved startup configuration, never {@code null}
     */
    public static StartupConfig resolveStartupConfig() {
        Map<String, Object> root = ConfigResources.load();
        return new StartupConfig(ConfigLoader.load(root), ConfigLoader.loadProperties(root),
                ConfigLoader.loadLogging(root));
    }

    /**
     * Configuration resolved once at application startup.
     * @param config the application configuration
     * @param properties the resolved property map for conditional bean expressions
     * @param loggingConfig the logging configuration
     * @author Tang
     */
    public record StartupConfig(AppConfig config, Map<String, Object> properties,
                                LoggingConfig loggingConfig) {
    }

    /**
     * Creates the plugin manager when plugins are enabled in the top-level {@code plugin} section.
     * Controllers registered by plugins are mapped to dynamic routes on the running server,
     * and {@link org.tenonframework.plugin.PluginContext#getBean(Class)} resolves application
     * beans from the refreshed context.
     * @param pluginConfig the plugin configuration
     * @param contextRef the application context reference, populated after refresh
     * @param serverRef the server reference, populated before plugins are started
     * @return the plugin manager, or {@code null} when plugins are disabled
     */
    private static PluginManager createPluginManager(PluginConfig pluginConfig,
                                                     AtomicReference<AppContext> contextRef,
                                                     AtomicReference<Server> serverRef) {
        if (!pluginConfig.isEnabled()) {
            return null;
        }
        PluginControllerRegistrar registrar = new PluginControllerRegistrar() {
            @Override
            public void register(String pluginId, List<Object> controllers) {
                Server server = serverRef.get();
                if (server == null) {
                    throw new IllegalStateException(
                            "Server is not ready to accept plugin routes: " + pluginId);
                }
                server.registerRoutes(pluginId, controllers.toArray());
            }

            @Override
            public void unregister(String pluginId) {
                Server server = serverRef.get();
                if (server != null) {
                    server.unregisterRoutes(pluginId);
                }
            }
        };
        Path directory = Path.of(pluginConfig.getDirectory());
        LOG.info("Plugin runtime enabled, directory: " + directory.toAbsolutePath().normalize());
        return PluginManager.builder()
                .pluginsDirectory(directory)
                .parentClassLoader(Thread.currentThread().getContextClassLoader())
                .hostServices(type -> {
                    AppContext context = contextRef.get();
                    if (context == null) {
                        throw new IllegalStateException("Application context is not ready");
                    }
                    return context.getBean(type);
                })
                .controllerRegistrar(registrar)
                .childFirstPackages(
                        pluginConfig.getChildFirstPackages().toArray(new String[0]))
                .unloadTimeoutMillis(pluginConfig.getUnloadTimeoutMillis())
                .build();
    }

    /**
     * Discovers optional Guice module providers through the {@link ServiceLoader} SPI.
     * @return the sorted providers
     */
    private static List<TenonModuleProvider> discoverModuleProviders() {
        List<TenonModuleProvider> providers = new ArrayList<>();
        for (TenonModuleProvider provider : ServiceLoader.load(TenonModuleProvider.class)) {
            providers.add(provider);
        }
        providers.sort(Comparator.comparingInt(TenonModuleProvider::order));
        if (!providers.isEmpty()) {
            LOG.info("Discovered " + providers.size() + " Tenon module provider(s)");
        }
        return providers;
    }

    /**
     * Applies the logging configuration resolved from {@code config.yml}.
     * @param loggingConfig the logging configuration
     * @param appName the application name used to resolve log file placeholders
     */
    private static void configureLogging(LoggingConfig loggingConfig, String appName) {
        Map<String, String> properties = Collections.singletonMap("app.name", appName);
        LogbackConfigurator.configure(loggingConfig, properties);
    }

    /**
     * Resolves the component scan root from the entry class.
     * @param mainClass the application entry class
     * @return the package name
     */
    private static String resolveBasePackage(Class<?> mainClass) {
        Package pkg = mainClass.getPackage();
        return pkg == null || pkg.getName().isEmpty() ? "" : pkg.getName();
    }

    /**
     * Finds JSR-356 {@code @ServerEndpoint} classes reflectively so that {@code tenon-app} does
     * not need a compile-time dependency on the Jakarta WebSocket API.
     * @param classes the discovered classes in the application base package
     * @return the annotated endpoint classes
     */
    private static List<Class<?>> scanWebSocketEndpoints(List<Class<?>> classes) {
        List<Class<?>> endpoints = new ArrayList<>();
        for (Class<?> clazz : classes) {
            for (Annotation annotation : clazz.getAnnotations()) {
                if ("jakarta.websocket.server.ServerEndpoint".equals(
                        annotation.annotationType().getName())) {
                    endpoints.add(clazz);
                    break;
                }
            }
        }
        return endpoints;
    }

    /**
     * Builds the environment with the application properties exposed as configuration keys.
     * @param config the application configuration
     * @return the populated environment
     */
    private static StandardEnvironment createEnvironment(AppConfig config) {
        StandardEnvironment environment = new StandardEnvironment();
        environment.setProperty("app.name", config.getName());
        environment.setProperty("app.port", String.valueOf(config.getPort()));
        environment.setProperty("app.env", config.getEnv());
        return environment;
    }
}
