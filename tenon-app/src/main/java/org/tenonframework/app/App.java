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
import org.tenonframework.server.ServerFactory;
import org.tenonframework.server.ServerOptions;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;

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
            List<com.google.inject.Module> modules = new ArrayList<>();
            modules.add(new TenonModule(properties, basePackage));
            List<TenonModuleProvider> providers = discoverModuleProviders();
            for (TenonModuleProvider provider : providers) {
                modules.add(provider.getModule(new String[]{basePackage}));
            }
            GuiceBeanFactory beanFactory = new GuiceBeanFactory(
                    definitions, modules.toArray(new com.google.inject.Module[0]));

            StandardEnvironment environment = createEnvironment(config);
            DefaultAppContext context = new DefaultAppContext(
                    beanFactory, environment, new ApplicationEventMulticaster(), null);
            context.refresh();

            try {
                ServerOptions options = ServerOptions.builder()
                        .port(config.getPort())
                        .appContext(context)
                        .webConfig(config.getWeb())
                        .serverConfig(config.getServerConfig())
                        .websocketEndpoints(scanWebSocketEndpoints(
                                scanner.scanClasses(basePackage)))
                        .build();
                ServerFactory.create(options).start();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Tenon server interrupted", e);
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
