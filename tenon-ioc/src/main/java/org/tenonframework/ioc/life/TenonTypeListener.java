package org.tenonframework.ioc.life;

import com.google.inject.TypeLiteral;
import com.google.inject.spi.InjectionListener;
import com.google.inject.spi.TypeEncounter;
import com.google.inject.spi.TypeListener;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Guice TypeListener that registers {@code @PostConstruct} and {@code @PreDestroy} lifecycle callbacks.
 *
 * <p>Each instance owns its destruction registry, so callbacks are isolated per injector.</p>
 *
 * @author Tang
 */
public final class TenonTypeListener implements TypeListener {

    private static final Log LOG = LogFactory.getLog(TenonTypeListener.class);

    private final List<DestroyEntry> destroyEntries = new CopyOnWriteArrayList<>();

    /**
     * Registers lifecycle callbacks for the injected type.
     * @param typeLiteral the typeLiteral
     * @param encounter the encounter
     */
    @Override
    public <I> void hear(TypeLiteral<I> typeLiteral, TypeEncounter<I> encounter) {
        Class<?> raw = typeLiteral.getRawType();
        for (Method method : raw.getDeclaredMethods()) {
            if (method.isAnnotationPresent(PostConstruct.class) && method.getParameterCount() == 0) {
                registerInit(encounter, method);
            } else if (method.isAnnotationPresent(PreDestroy.class) && method.getParameterCount() == 0) {
                registerDestroy(encounter, method);
            }
        }
    }

    /**
     * Registers a post-injection initialization callback.
     * @param encounter the encounter
     * @param method the method
     */
    private <I> void registerInit(TypeEncounter<I> encounter, Method method) {
        method.setAccessible(true);
        encounter.register((InjectionListener<I>) injectee -> invokeInitMethod(injectee, method));
    }

    /**
     * Registers a destruction callback to be invoked at container shutdown.
     * @param encounter the encounter
     * @param method the method
     */
    private <I> void registerDestroy(TypeEncounter<I> encounter, Method method) {
        method.setAccessible(true);
        encounter.register((InjectionListener<I>) injectee ->
                destroyEntries.add(new DestroyEntry(injectee, method)));
    }

    /**
     * Invokes all no-arg {@code @PostConstruct} methods on an object created outside Guice's constructor
     * injection path, such as the result of an {@code @Bean} factory method.
     * @param instance the initialized bean
     */
    public void invokeInit(Object instance) {
        for (Method method : instance.getClass().getDeclaredMethods()) {
            if (method.isAnnotationPresent(PostConstruct.class) && method.getParameterCount() == 0) {
                method.setAccessible(true);
                invokeInitMethod(instance, method);
            }
        }
    }

    /**
     * Registers all no-arg {@code @PreDestroy} methods of an object created outside Guice's
     * constructor injection path, such as the result of an {@code @Bean} factory method.
     * @param instance the bean to register for destruction
     */
    public void registerDestroy(Object instance) {
        for (Method method : instance.getClass().getDeclaredMethods()) {
            if (method.isAnnotationPresent(PreDestroy.class) && method.getParameterCount() == 0) {
                method.setAccessible(true);
                destroyEntries.add(new DestroyEntry(instance, method));
            }
        }
    }

    /**
     * Invokes an {@code @PostConstruct} method and translates reflection failures.
     * @param instance the target instance
     * @param method the init method
     */
    private static void invokeInitMethod(Object instance, Method method) {
        try {
            method.invoke(instance);
        } catch (ReflectiveOperationException e) {
            LOG.error("Failed to invoke @PostConstruct method: " + method.getName(), e);
            throw new IllegalStateException("PostConstruct callback failed", e);
        }
    }

    /**
     * Invokes all registered destruction callbacks in reverse registration order.
     */
    public void destroyAll() {
        for (int i = destroyEntries.size() - 1; i >= 0; i--) {
            DestroyEntry entry = destroyEntries.get(i);
            try {
                entry.method.invoke(entry.instance);
            } catch (ReflectiveOperationException e) {
                LOG.warn("Failed to invoke @PreDestroy method: " + entry.method.getName(), e);
            }
        }
        destroyEntries.clear();
    }

    /**
     * Tenon framework class DestroyEntry.
     *
     * @author Tang
     */
    private static final class DestroyEntry {
        private final Object instance;
        private final Method method;

        /**
         * Creates a new DestroyEntry.
         * @param instance the instance
         * @param method the method
         */
        private DestroyEntry(Object instance, Method method) {
            this.instance = instance;
            this.method = method;
        }
    }
}
