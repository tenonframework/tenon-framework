package org.tenonframework.ioc.bind;

import com.google.inject.AbstractModule;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provider;
import com.google.inject.Scopes;
import com.google.inject.matcher.Matchers;
import com.google.inject.name.Names;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.condition.BeanRegistry;
import org.tenonframework.ioc.condition.ConditionEvaluator;
import org.tenonframework.ioc.life.TenonTypeListener;
import org.tenonframework.ioc.mark.RequestScope;
import org.tenonframework.ioc.scope.RequestScopeImpl;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Guice module that scans components, applies scopes, and registers lifecycle listeners.
 *
 * @author Tang
 */
public final class TenonModule extends AbstractModule {

    private static final Log LOG = LogFactory.getLog(TenonModule.class);

    private final String[] basePackages;
    private final ClassPathScanner scanner;
    private final Map<String, Object> properties;

    /**
     * Creates a new TenonModule without application properties.
     * @param basePackages the basePackages
     */
    public TenonModule(String... basePackages) {
        this(Collections.emptyMap(), basePackages);
    }

    /**
     * Creates a new TenonModule with resolved application properties for conditional beans.
     * @param properties the resolved application properties
     * @param basePackages the basePackages
     */
    public TenonModule(Map<String, Object> properties, String... basePackages) {
        this.basePackages = basePackages;
        this.scanner = new ClassPathScanner();
        this.properties = properties == null ? Collections.emptyMap() : properties;
    }

    /**
     * Configures Guice bindings for the test module.
     */
    @Override
    protected void configure() {
        // 1. Register the request scope.
        bindScope(RequestScope.class, new RequestScopeImpl());

        // 2. Register the lifecycle listener and expose it so the container and @Bean
        //    providers can reach the same destroy registry for this injector.
        TenonTypeListener lifeListener = new TenonTypeListener();
        bindListener(Matchers.any(), lifeListener);
        bind(TenonTypeListener.class).toInstance(lifeListener);

        // 3. Scan and bind components and factory methods.
        Set<Class<?>> boundTypes = new HashSet<>();
        Set<String> boundNames = new HashSet<>();
        BeanRegistry registry = new BeanRegistry();
        for (BeanDefinition def : scanner.scan(basePackages)) {
            if (!ConditionEvaluator.matches(def.getConditions(), def.getType(),
                    properties, registry)) {
                LOG.debug("Skip component '" + def.getName() + "' because its condition did not match");
                continue;
            }
            bindComponent(def, boundTypes, boundNames, registry);
        }
        for (FactoryMethodDefinition def : scanner.scanBeanMethods(basePackages)) {
            if (!ConditionEvaluator.matches(def.getConditions(), def.getReturnType(),
                    properties, registry)) {
                LOG.debug("Skip @Bean '" + def.getName() + "' because its condition did not match");
                continue;
            }
            bindBeanMethod(def, boundTypes, boundNames, registry);
        }
    }

    /**
     * Binds a single component with its scope and optional name.
     * @param def the def
     * @param boundTypes the already bound types
     * @param boundNames the already bound bean names
     * @param registry the registry of already registered bean definitions
     */
    private <T> void bindComponent(BeanDefinition def, Set<Class<?>> boundTypes,
                                   Set<String> boundNames, BeanRegistry registry) {
        Class<T> type = castType(def.getType());
        if (boundTypes.add(type)) {
            if (type.isAnnotationPresent(RequestScope.class)) {
                bind(type).in(RequestScope.class);
            } else {
                // Default to lazy singleton; eager initialization is controlled explicitly.
                bind(type).in(Scopes.SINGLETON);
            }
        }
        if (boundNames.add(def.getName())) {
            bind(Key.get(type, Names.named(def.getName()))).to(Key.get(type));
        }
        registry.register(type, def.getName());
    }

    /**
     * Binds a factory method as a singleton bean and registers its name alias.
     * @param def the factory method definition
     * @param boundTypes the already bound types
     * @param boundNames the already bound bean names
     * @param registry the registry of already registered bean definitions
     */
    private <T> void bindBeanMethod(FactoryMethodDefinition def, Set<Class<?>> boundTypes,
                                    Set<String> boundNames, BeanRegistry registry) {
        Class<T> type = castType(def.getReturnType());
        Provider<T> provider = new BeanMethodProvider<>(
                def, getProvider(Injector.class), properties);
        boolean primaryBound = boundTypes.add(type);
        if (primaryBound) {
            bind(type).toProvider(provider).in(Scopes.SINGLETON);
        }
        if (boundNames.add(def.getName())) {
            Key<T> namedKey = Key.get(type, Names.named(def.getName()));
            if (primaryBound) {
                bind(namedKey).to(Key.get(type));
            } else {
                bind(namedKey).toProvider(provider).in(Scopes.SINGLETON);
            }
        }
        registry.register(type, def.getName());
    }

    /**
     * Casts a raw class token to a parameterized class token.
     * @param type the type
     * @return the result
     */
    @SuppressWarnings("unchecked")
    private static <T> Class<T> castType(Class<?> type) {
        return (Class<T>) type;
    }
}
