package org.tenonframework.context;

import org.tenonframework.ioc.bind.BeanFactory;
import org.tenonframework.context.env.Environment;
import org.tenonframework.context.event.ApplicationEvent;
import org.tenonframework.context.message.MessageSource;

/**
 * Read-only view of the application context that combines the IOC container, environment,
 * event publishing and message resolution.
 *
 * <p>This is the interface handed to application code. Lifecycle operations are deliberately
 * excluded: {@link ConfigurableAppContext#refresh()} and {@link ConfigurableAppContext#close()}
 * belong to the bootstrap layer, which owns the startup and graceful-shutdown sequence.</p>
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
}
