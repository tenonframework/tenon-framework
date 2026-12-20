package org.tenonframework.ioc.life;

import com.google.inject.TypeLiteral;
import com.google.inject.spi.InjectionListener;
import com.google.inject.spi.TypeEncounter;
import com.google.inject.spi.TypeListener;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Destroy;
import org.tenonframework.ioc.mark.Init;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Guice TypeListener that registers {@code @Init} and {@code @Destroy} lifecycle callbacks.
 *
 * @author Tang
 */
public final class TenonTypeListener implements TypeListener {

    private static final Log LOG = LogFactory.getLog(TenonTypeListener.class);

    private static final List<DestroyEntry> DESTROY_ENTRIES = new CopyOnWriteArrayList<>();

    /**
     * Registers lifecycle callbacks for the injected type.
     * @param typeLiteral the typeLiteral
     * @param encounter the encounter
     */
    @Override
    public <I> void hear(TypeLiteral<I> typeLiteral, TypeEncounter<I> encounter) {
        Class<?> raw = typeLiteral.getRawType();
        for (Method method : raw.getDeclaredMethods()) {
            if (method.isAnnotationPresent(Init.class) && method.getParameterCount() == 0) {
                registerInit(encounter, method);
            } else if (method.isAnnotationPresent(Destroy.class) && method.getParameterCount() == 0) {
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
        encounter.register((InjectionListener<I>) injectee -> {
            try {
                method.invoke(injectee);
            } catch (ReflectiveOperationException e) {
                LOG.error("Failed to invoke @Init method: " + method.getName(), e);
                throw new IllegalStateException("Init callback failed", e);
            }
        });
    }

    /**
     * Registers a destruction callback to be invoked at container shutdown.
     * @param encounter the encounter
     * @param method the method
     */
    private <I> void registerDestroy(TypeEncounter<I> encounter, Method method) {
        method.setAccessible(true);
        // Register the injected instance so destruction can be invoked on the real object.
        encounter.register((InjectionListener<I>) injectee ->
                DESTROY_ENTRIES.add(new DestroyEntry(injectee, method)));
    }

    /**
     * Invokes all registered destruction callbacks.
     */
    public static void destroyAll() {
        for (int i = DESTROY_ENTRIES.size() - 1; i >= 0; i--) {
            DestroyEntry entry = DESTROY_ENTRIES.get(i);
            try {
                entry.method.invoke(entry.instance);
            } catch (ReflectiveOperationException e) {
                LOG.warn("Failed to invoke @Destroy method: " + entry.method.getName(), e);
            }
        }
        DESTROY_ENTRIES.clear();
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
