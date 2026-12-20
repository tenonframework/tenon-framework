package org.tenonframework.ioc.bind;

import com.google.inject.AbstractModule;
import com.google.inject.Key;
import com.google.inject.Scopes;
import com.google.inject.matcher.Matchers;
import com.google.inject.name.Names;
import com.google.inject.spi.TypeListener;
import org.tenonframework.ioc.life.TenonTypeListener;
import org.tenonframework.ioc.mark.RequestScope;
import org.tenonframework.ioc.scope.RequestScopeImpl;

import java.util.Set;

/**
 * Guice module that scans components, applies scopes, and registers lifecycle listeners.
 *
 * @author Tang
 */
public final class TenonModule extends AbstractModule {

    private final String[] basePackages;
    private final ClassPathScanner scanner;

    /**
     * Creates a new TenonModule.
     * @param basePackages the basePackages
     */
    public TenonModule(String... basePackages) {
        this.basePackages = basePackages;
        this.scanner = new ClassPathScanner();
    }

    /**
     * Configures Guice bindings for the test module.
     */
    @Override
    protected void configure() {
        // 1. Register the request scope.
        bindScope(RequestScope.class, new RequestScopeImpl());

        // 2. Register the lifecycle listener.
        TypeListener lifeListener = new TenonTypeListener();
        bindListener(Matchers.any(), lifeListener);

        // 3. Scan and bind components.
        Set<BeanDefinition> definitions = scanner.scan(basePackages);
        for (BeanDefinition def : definitions) {
            // Use a generic helper to avoid wildcard type-inference ambiguity in javac.
            bindComponent(def);
        }
    }

    /**
     * Binds a single component with its scope and optional name.
     * @param def the def
     */
    private <T> void bindComponent(BeanDefinition def) {
        Class<T> type = castType(def.getType());
        if (type.isAnnotationPresent(RequestScope.class)) {
            bind(type).in(RequestScope.class);
        } else {
            // Default to lazy singleton; eager initialization is controlled explicitly.
            bind(type).in(Scopes.SINGLETON);
        }
        // Named binding from @Component("xxx") or the default class name.
        Key<T> namedKey = Key.get(type, Names.named(def.getName()));
        // Link the alias to the primary binding so both names share one instance.
        bind(namedKey).to(Key.get(type));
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
