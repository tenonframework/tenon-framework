package org.tenonframework.context.event;

/**
 * Listener callback for application events of a specific type.
 *
 * @param <E> the event type
 * @author Tang
 */
public interface ApplicationListener<E extends ApplicationEvent> {

    /**
     * Performs on Application Event operations.
     * @param event the event
     */
    void onApplicationEvent(E event);

    default Class<E> getEventType() {
        return null;
    }
}
