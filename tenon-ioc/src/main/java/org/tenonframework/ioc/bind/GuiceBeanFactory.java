package org.tenonframework.ioc.bind;

import com.google.inject.Binding;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Module;
import com.google.inject.name.Named;
import org.tenonframework.core.tool.Assert;
import org.tenonframework.ioc.life.TenonTypeListener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * BeanFactory implementation backed by a Guice Injector.
 *
 * @author Tang
 */
public class GuiceBeanFactory implements BeanFactory {

    private final Injector injector;
    private final Map<String, Class<?>> nameIndex = new HashMap<>();

    /**
     * Creates a new GuiceBeanFactory.
     * @param definitions the definitions
     * @param extraModules the extraModules
     */
    public GuiceBeanFactory(Set<BeanDefinition> definitions, Module... extraModules) {
        Assert.notNull(definitions, "definitions must not be null");
        for (BeanDefinition def : definitions) {
            nameIndex.put(def.getName(), def.getType());
        }
        // The caller supplies TenonModule; all modules are combined into one injector here.
        this.injector = Guice.createInjector(extraModules);
        indexNamedBindings();
    }

    /**
     * Creates a new GuiceBeanFactory.
     * @param injector the injector
     */
    public GuiceBeanFactory(Injector injector) {
        Assert.notNull(injector, "injector must not be null");
        this.injector = injector;
        indexNamedBindings();
    }

    /**
     * Indexes all explicit named bindings, including names declared by {@code @Bean} methods.
     */
    private void indexNamedBindings() {
        for (Binding<?> binding : injector.getAllBindings().values()) {
            Key<?> key = binding.getKey();
            if (key.getAnnotation() instanceof Named) {
                String name = ((Named) key.getAnnotation()).value();
                nameIndex.put(name, key.getTypeLiteral().getRawType());
            }
        }
    }

    /**
     * Returns a bean from the container.
     * @param type the type
     * @return the result
     */
    @Override
    public <T> T getBean(Class<T> type) {
        return injector.getInstance(type);
    }

    /**
     * Returns a bean from the container.
     * @param name the name
     * @return the result
     */
    @Override
    public Object getBean(String name) {
        Class<?> type = nameIndex.get(name);
        if (type == null) {
            throw new IllegalArgumentException("No bean named '" + name + "'");
        }
        return injector.getInstance(type);
    }

    /**
     * Returns all beans assignable to the given type.
     * @param type the type
     * @return the result
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T> List<T> getBeansOfType(Class<T> type) {
        List<T> result = new java.util.ArrayList<>();
        for (com.google.inject.Binding<?> binding : injector.getAllBindings().values()) {
            Key<?> key = binding.getKey();
            if (key.getAnnotation() instanceof com.google.inject.name.Named) {
                continue; // Skip alias bindings to avoid duplicates.
            }
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (type.isAssignableFrom(raw)) {
                result.add((T) injector.getInstance(key));
            }
        }
        return result;
    }

    /**
     * Checks whether a bean with the given name is registered.
     * @param name the name
     * @return the result
     */
    @Override
    public boolean containsBean(String name) {
        return nameIndex.containsKey(name);
    }

    /**
     * Releases resources held by this instance. Invoked by the configurable application context.
     */
    public void close() {
        Binding<TenonTypeListener> binding =
                injector.getExistingBinding(Key.get(TenonTypeListener.class));
        if (binding != null) {
            binding.getProvider().get().destroyAll();
        }
    }

    /**
     * Returns the injector.
     * @return the result
     */
    public Injector getInjector() {
        return injector;
    }
}
