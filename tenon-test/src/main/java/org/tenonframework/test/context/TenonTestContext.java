package org.tenonframework.test.context;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.util.Modules;
import org.tenonframework.app.AppConfig;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.context.ConfigurableAppContext;
import org.tenonframework.context.DefaultAppContext;
import org.tenonframework.context.env.StandardEnvironment;
import org.tenonframework.context.event.ApplicationEventMulticaster;
import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.ioc.bind.TenonModule;
import org.tenonframework.ioc.bind.TenonModuleProvider;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.test.mock.MockModule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;

/**
 * Creates Tenon application contexts for tests, including {@code @Stub} Mockito replacements and
 * configuration overrides declared by {@link TenonTest#properties()}.
 *
 * @author Tang
 */
public final class TenonTestContext {

    private TenonTestContext() {
    }

    /**
     * Registers the configuration overrides declared by the test class. The values stay active
     * until {@link #clearProperties()} is called.
     * @param testClass the test class
     * @return {@code true} when overrides were registered
     */
    public static boolean applyProperties(Class<?> testClass) {
        TenonTest annotation = testClass.getAnnotation(TenonTest.class);
        if (annotation != null && annotation.properties().length > 0) {
            PlaceholderResolver.setOverrideProperties(annotation.properties());
            return true;
        }
        return false;
    }

    /**
     * Restores the configuration property source that was active before the last registration.
     */
    public static void clearProperties() {
        PlaceholderResolver.clearOverrideProperties();
    }

    /**
     * Creates a Guice injector for the given test class. The application configuration is loaded
     * from {@code config.yml} with all active overrides applied and bound to {@link AppConfig}.
     * @param testClass the test class
     * @param packages optional scan packages; defaults to the test class package
     * @return the injector
     */
    public static Injector createInjector(Class<?> testClass, String... packages) {
        String[] basePackages = resolvePackages(testClass, packages);
        Map<String, Object> root = ConfigResources.load();
        return ConfigResources.withRoot(root,
                () -> createInjector(testClass, root, basePackages));
    }

    private static Injector createInjector(Class<?> testClass, Map<String, Object> root,
                                           String[] basePackages) {
        AppConfig config = ConfigLoader.load(root);
        Map<String, Object> properties = ConfigLoader.loadProperties(root);
        Module configModule = new AbstractModule() {
            /**
             * Configures Guice bindings for the test module.
             */
            @Override
            protected void configure() {
                bind(AppConfig.class).toInstance(config);
            }
        };
        List<Module> modules = new ArrayList<>();
        modules.add(new TenonModule(properties, basePackages));
        modules.add(configModule);
        for (TenonModuleProvider provider : discoverModuleProviders()) {
            modules.add(provider.getModule(basePackages));
        }
        Module real = Modules.combine(modules.toArray(new Module[0]));
        Set<Class<?>> stubs = MockModule.collectStubTypes(testClass);
        Module effective = stubs.isEmpty() ? real : MockModule.overrideWith(real, stubs);
        return Guice.createInjector(effective);
    }

    /**
     * Creates and refreshes an application context backed by the given injector.
     * @param injector the injector
     * @return the refreshed context
     */
    public static ConfigurableAppContext createContext(Injector injector) {
        AppConfig config = injector.getInstance(AppConfig.class);
        StandardEnvironment environment = new StandardEnvironment();
        environment.setProperty("app.name", config.getName());
        environment.setProperty("app.port", String.valueOf(config.getPort()));
        environment.setProperty("app.env", config.getEnv());
        DefaultAppContext context = new DefaultAppContext(
                new GuiceBeanFactory(injector), environment,
                new ApplicationEventMulticaster(), null);
        context.refresh();
        return context;
    }

    /**
     * Creates and refreshes an application context for the given test class.
     * @param testClass the test class
     * @param packages optional scan packages; defaults to the test class package
     * @return the refreshed context
     */
    public static ConfigurableAppContext create(Class<?> testClass, String... packages) {
        return createContext(createInjector(testClass, packages));
    }

    /**
     * Discovers optional Guice module providers through the Tenon SPI.
     * @return the sorted providers
     */
    private static List<TenonModuleProvider> discoverModuleProviders() {
        List<TenonModuleProvider> providers = new ArrayList<>();
        for (TenonModuleProvider provider : ServiceLoader.load(TenonModuleProvider.class)) {
            providers.add(provider);
        }
        providers.sort(Comparator.comparingInt(TenonModuleProvider::order));
        return providers;
    }

    private static String[] resolvePackages(Class<?> testClass, String[] packages) {
        if (packages != null && packages.length > 0) {
            return packages;
        }
        TenonTest annotation = testClass.getAnnotation(TenonTest.class);
        if (annotation != null && annotation.basePackages().length > 0) {
            return annotation.basePackages();
        }
        return new String[]{testClass.getPackageName()};
    }
}
