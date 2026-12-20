package org.tenonframework.ioc.bind;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Module;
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
    }

    /**
     * Creates a new GuiceBeanFactory.
     * @param injector the injector
     */
    public GuiceBeanFactory(Injector injector) {
        Assert.notNull(injector, "injector must not be null");
        this.injector = injector;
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
     * Releases resources held by this instance.
     */
    @Override
    public void close() {
        TenonTypeListener.destroyAll();
    }

    /**
     * Returns the injector.
     * @return the result
     */
    public Injector getInjector() {
        return injector;
    }
}
