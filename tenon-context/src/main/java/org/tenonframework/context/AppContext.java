package org.tenonframework.context;

import org.tenonframework.ioc.bind.BeanFactory;
import org.tenonframework.context.env.Environment;
import org.tenonframework.context.event.ApplicationEvent;
import org.tenonframework.context.message.MessageSource;

/**
 * Central application context that combines the IOC container, resource loading, event publishing, and message resolution.
 *
 * @author Tang
 */
public interface AppContext extends BeanFactory, MessageSource {

    /**
     * Returns the current environment.
     * @return the result
     */
    Environment getEnvironment();

    /**
     * Publishes an application event to all registered listeners.
     * @param event the event
     */
    void publishEvent(ApplicationEvent event);

    /**
     * Injects dependencies into an existing object instance.
     * @param instance the instance
     */
    void injectMembers(Object instance);

    /**
     * Refreshes the application context and publishes a refreshed event.
     */
    void refresh();

    /**
     * Releases resources held by this instance.
     */
    @Override
    void close();
}
