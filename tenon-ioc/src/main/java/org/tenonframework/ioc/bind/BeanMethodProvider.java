package org.tenonframework.ioc.bind;

import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provider;
import com.google.inject.name.Named;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.ioc.life.TenonTypeListener;
import org.tenonframework.ioc.mark.Value;

import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Guice provider that invokes a discovered {@code @Bean} factory method.
 *
 * @param <T> the bean type
 * @author Tang
 */
final class BeanMethodProvider<T> implements Provider<T> {

    private final FactoryMethodDefinition definition;
    private final Provider<Injector> injectorProvider;
    private final Map<String, Object> properties;

    /**
     * Creates a new BeanMethodProvider.
     * @param definition the factory method definition
     * @param injectorProvider the injector provider
     * @param properties the resolved application properties
     */
    BeanMethodProvider(FactoryMethodDefinition definition, Provider<Injector> injectorProvider,
                       Map<String, Object> properties) {
        this.definition = definition;
        this.injectorProvider = injectorProvider;
        this.properties = properties;
    }

    @Override
    @SuppressWarnings("unchecked")
    public T get() {
        Injector injector = injectorProvider.get();
        Object config = injector.getInstance(definition.getConfigType());
        Object[] arguments = resolveArguments(injector, definition.getMethod());
        Method method = definition.getMethod();
        try {
            method.setAccessible(true);
            Object result = method.invoke(config, arguments);
            if (result == null) {
                throw new IllegalStateException(
                        "@Bean method returned null: " + method.toGenericString());
            }
            applyLifecycle(injector, result);
            return (T) result;
        } catch (InvocationTargetException e) {
            Throwable cause = e.getTargetException();
            throw new IllegalStateException(
                    "Failed to invoke @Bean method: " + method.toGenericString(), cause);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(
                    "Cannot access @Bean method: " + method.toGenericString(), e);
        }
    }

    /**
     * Applies lifecycle callbacks to an object produced by a factory method. Guice's
     * {@code TypeListener} does not observe instances returned by a {@code toProvider} binding,
     * so {@code @PostConstruct} and {@code @PreDestroy} are triggered explicitly here.
     * @param injector the injector that owns the bean
     * @param bean the produced bean
     */
    private void applyLifecycle(Injector injector, Object bean) {
        Binding<TenonTypeListener> binding =
                injector.getExistingBinding(Key.get(TenonTypeListener.class));
        if (binding == null) {
            return;
        }
        TenonTypeListener listener = binding.getProvider().get();
        listener.invokeInit(bean);
        listener.registerDestroy(bean);
    }

    /**
     * Resolves factory method arguments from the injector or {@code @Value} placeholders.
     * @param injector the injector
     * @param method the factory method
     * @return the arguments
     */
    private Object[] resolveArguments(Injector injector, Method method) {
        Class<?>[] types = method.getParameterTypes();
        Annotation[][] annotations = method.getParameterAnnotations();
        Object[] arguments = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            Value value = find(annotations[i], Value.class);
            if (value != null) {
                String text = PlaceholderResolver.resolve(value.value(),
                        PlaceholderResolver.defaultLookup(PlaceholderResolver.flatten(properties)));
                arguments[i] = convert(text, types[i]);
            } else {
                Named named = find(annotations[i], Named.class);
                arguments[i] = named == null
                        ? injector.getInstance(types[i])
                        : injector.getInstance(Key.get(types[i], named));
            }
        }
        return arguments;
    }

    /**
     * Finds an annotation of the requested type.
     * @param annotations the annotations
     * @param type the annotation type
     * @param <A> the annotation type
     * @return the annotation, or {@code null} when absent
     */
    private static <A extends Annotation> A find(Annotation[] annotations, Class<A> type) {
        for (Annotation annotation : annotations) {
            if (type.isInstance(annotation)) {
                return type.cast(annotation);
            }
        }
        return null;
    }

    /**
     * Converts a resolved placeholder text to the requested scalar type.
     * @param text the text
     * @param type the target type
     * @return the converted value
     */
    private static Object convert(String text, Class<?> type) {
        if (type == String.class || type == CharSequence.class) {
            return text;
        }
        if (type == boolean.class || type == Boolean.class) {
            return Boolean.valueOf(text);
        }
        if (type == int.class || type == Integer.class) {
            return Integer.valueOf(text);
        }
        if (type == long.class || type == Long.class) {
            return Long.valueOf(text);
        }
        if (type == double.class || type == Double.class) {
            return Double.valueOf(text);
        }
        if (type == float.class || type == Float.class) {
            return Float.valueOf(text);
        }
        if (type == short.class || type == Short.class) {
            return Short.valueOf(text);
        }
        if (type == byte.class || type == Byte.class) {
            return Byte.valueOf(text);
        }
        throw new IllegalStateException("Unsupported @Value parameter type: " + type.getName());
    }
}
