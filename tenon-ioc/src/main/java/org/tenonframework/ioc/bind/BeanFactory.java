package org.tenonframework.ioc.bind;

import java.util.List;

/**
 * Facade over the IOC container for type-based and name-based bean lookup.
 *
 * @author Tang
 */
public interface BeanFactory {

    /**
     * Returns a bean from the container.
     * @param type the type
     * @return the result
     */
    <T> T getBean(Class<T> type);

    /**
     * Returns a bean from the container.
     * @param name the name
     * @return the result
     */
    Object getBean(String name);

    /**
     * Returns all beans assignable to the given type.
     * @param type the type
     * @return the result
     */
    <T> List<T> getBeansOfType(Class<T> type);

    /**
     * Checks whether a bean with the given name is registered.
     * @param name the name
     * @return the result
     */
    boolean containsBean(String name);

    /**
     * Releases resources held by this instance.
     */
    void close();
}
