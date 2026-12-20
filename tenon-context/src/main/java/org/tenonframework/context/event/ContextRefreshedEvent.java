package org.tenonframework.context.event;

/**
 * Event published when the application context has been refreshed.
 *
 * @author Tang
 */
public final class ContextRefreshedEvent extends ApplicationEvent {

    /**
     * Creates a new ContextRefreshedEvent.
     * @param source the source
     */
    public ContextRefreshedEvent(Object source) {
        super(source);
    }
}
