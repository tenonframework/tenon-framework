package org.tenonframework.ioc.bind;

/**
 * Immutable metadata describing a discovered component: type, name, and eager-init flag.
 *
 * @author Tang
 */
public final class BeanDefinition {

    private final Class<?> type;
    private final String name;
    private final boolean eager;

    /**
     * Creates a new BeanDefinition.
     * @param type the type
     * @param name the name
     * @param eager the eager
     */
    public BeanDefinition(Class<?> type, String name, boolean eager) {
        this.type = type;
        this.name = name;
        this.eager = eager;
    }

    /**
     * Returns the bean type.
     * @return the result
     */
    public Class<?> getType() {
        return type;
    }

    /**
     * Returns the name of this subject.
     * @return the result
     */
    public String getName() {
        return name;
    }

    /**
     * Checks whether the eager.
     * @return the result
     */
    public boolean isEager() {
        return eager;
    }
}
