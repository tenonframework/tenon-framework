package org.tenonframework.ioc.bind;

import java.util.List;

/**
 * Read-only facade over the IOC container for type-based and name-based bean lookup.
 *
 * <p>Lifecycle methods such as {@code close()} deliberately live on the configurable
 * context layer, so that callers holding this interface cannot tear down the container.</p>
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
}
