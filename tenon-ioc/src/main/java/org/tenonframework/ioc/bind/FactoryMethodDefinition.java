package org.tenonframework.ioc.bind;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable metadata describing a discovered {@code @Bean} factory method.
 *
 * @author Tang
 */
public final class FactoryMethodDefinition {

    private final Class<?> configType;
    private final Method method;
    private final String name;
    private final Class<?> returnType;
    private final List<AnnotatedElement> conditions;

    /**
     * Creates a new FactoryMethodDefinition without conditions.
     * @param configType the declaring configuration class
     * @param method the factory method
     * @param name the bean name
     * @param returnType the bean type
     */
    public FactoryMethodDefinition(Class<?> configType, Method method, String name,
                                   Class<?> returnType) {
        this(configType, method, name, returnType, Collections.emptyList());
    }

    /**
     * Creates a new FactoryMethodDefinition.
     * @param configType the declaring configuration class
     * @param method the factory method
     * @param name the bean name
     * @param returnType the bean type
     * @param conditions the annotated elements declaring conditions
     */
    public FactoryMethodDefinition(Class<?> configType, Method method, String name,
                                   Class<?> returnType, List<AnnotatedElement> conditions) {
        this.configType = configType;
        this.method = method;
        this.name = name;
        this.returnType = returnType;
        this.conditions = conditions == null
                ? Collections.emptyList() : Collections.unmodifiableList(conditions);
    }

    /**
     * Returns the declaring configuration class.
     * @return the result
     */
    public Class<?> getConfigType() {
        return configType;
    }

    /**
     * Returns the factory method.
     * @return the result
     */
    public Method getMethod() {
        return method;
    }

    /**
     * Returns the bean name.
     * @return the result
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the bean type.
     * @return the result
     */
    public Class<?> getReturnType() {
        return returnType;
    }

    /**
     * Returns the annotated elements declaring conditions that must all match.
     * @return the result
     */
    public List<AnnotatedElement> getConditions() {
        return conditions;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof FactoryMethodDefinition)) {
            return false;
        }
        FactoryMethodDefinition that = (FactoryMethodDefinition) other;
        return Objects.equals(configType, that.configType) && Objects.equals(method, that.method);
    }

    @Override
    public int hashCode() {
        return Objects.hash(configType, method);
    }
}
