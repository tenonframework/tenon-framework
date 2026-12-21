package org.tenonframework.ioc.condition;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Snapshot of bean definitions registered during container configuration.
 *
 * <p>The registry is used by bean conditions to decide whether a component or factory
 * method can be registered. It tracks definitions rather than instances, matching the
 * behaviour of conditional bean registration.</p>
 *
 * @author Tang
 */
public final class BeanRegistry {

    private final Set<Class<?>> types = new LinkedHashSet<>();
    private final Set<String> names = new LinkedHashSet<>();

    /**
     * Registers a bean definition.
     * @param type the bean type, may be {@code null}
     * @param name the bean name, may be {@code null}
     */
    public void register(Class<?> type, String name) {
        if (type != null) {
            types.add(type);
        }
        if (name != null && !name.trim().isEmpty()) {
            names.add(name.trim());
        }
    }

    /**
     * Checks whether a bean assignable to the given type is registered.
     * @param type the requested type
     * @return {@code true} when a matching bean definition exists
     */
    public boolean containsType(Class<?> type) {
        if (type == null) {
            return false;
        }
        for (Class<?> registered : types) {
            if (type.isAssignableFrom(registered)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether a bean with the given name is registered.
     * @param name the requested name
     * @return {@code true} when a matching bean definition exists
     */
    public boolean containsName(String name) {
        return name != null && names.contains(name.trim());
    }
}
