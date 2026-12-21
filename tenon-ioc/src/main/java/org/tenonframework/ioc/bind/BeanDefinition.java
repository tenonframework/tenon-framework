package org.tenonframework.ioc.bind;

import java.lang.reflect.AnnotatedElement;
import java.util.Collections;
import java.util.List;

/**
 * Immutable metadata describing a discovered component: type, name, eager-init flag and conditions.
 *
 * @author Tang
 */
public final class BeanDefinition {

    private final Class<?> type;
    private final String name;
    private final boolean eager;
    private final List<AnnotatedElement> conditions;

    /**
     * Creates a new BeanDefinition without conditions.
     * @param type the type
     * @param name the name
     * @param eager the eager
     */
    public BeanDefinition(Class<?> type, String name, boolean eager) {
        this(type, name, eager, Collections.emptyList());
    }

    /**
     * Creates a new BeanDefinition.
     * @param type the type
     * @param name the name
     * @param eager the eager
     * @param conditions the annotated elements declaring conditions
     */
    public BeanDefinition(Class<?> type, String name, boolean eager,
                          List<AnnotatedElement> conditions) {
        this.type = type;
        this.name = name;
        this.eager = eager;
        this.conditions = conditions == null
                ? Collections.emptyList() : Collections.unmodifiableList(conditions);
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

    /**
     * Returns the annotated elements declaring conditions for this component.
     * @return the result
     */
    public List<AnnotatedElement> getConditions() {
        return conditions;
    }
}
