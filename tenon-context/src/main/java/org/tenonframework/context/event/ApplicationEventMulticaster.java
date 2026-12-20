package org.tenonframework.context.event;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

/**
 * Registry and dispatcher for application event listeners, with optional asynchronous dispatch.
 *
 * @author Tang
 */
public final class ApplicationEventMulticaster {

    private static final Log LOG = LogFactory.getLog(ApplicationEventMulticaster.class);

    private final List<ApplicationListener<?>> listeners = new CopyOnWriteArrayList<>();
    private final Executor asyncExecutor;

    /**
     * Creates a new ApplicationEventMulticaster.
     */
    public ApplicationEventMulticaster() {
        this(null);
    }

    /**
     * Creates a new ApplicationEventMulticaster.
     * @param asyncExecutor the asyncExecutor
     */
    public ApplicationEventMulticaster(Executor asyncExecutor) {
        this.asyncExecutor = asyncExecutor;
    }

    /**
     * Registers an application event listener.
     * @param listener the listener
     */
    public void addListener(ApplicationListener<?> listener) {
        listeners.add(listener);
    }

    /**
     * Delivers an event to all listeners that support it.
     * @param event the event
     */
    public void multicastEvent(ApplicationEvent event) {
        for (ApplicationListener<?> listener : listeners) {
            if (supports(listener, event)) {
                dispatch(listener, event);
            }
        }
    }

    /**
     * Checks whether a listener supports the given event type.
     * @param listener the listener
     * @param event the event
     * @return the result
     */
    @SuppressWarnings("unchecked")
    private boolean supports(ApplicationListener<?> listener, ApplicationEvent event) {
        Class<?> type = listener.getEventType();
        return type == null || type.isInstance(event);
    }

    /**
     * Dispatches an event to a single listener.
     * @param listener the listener
     * @param event the event
     */
    @SuppressWarnings("unchecked")
    private void dispatch(ApplicationListener<?> listener, ApplicationEvent event) {
        Runnable task = () -> {
            try {
                ((ApplicationListener<ApplicationEvent>) listener).onApplicationEvent(event);
            } catch (RuntimeException e) {
                LOG.error("Event listener failed: " + listener.getClass().getName(), e);
            }
        };
        if (asyncExecutor != null) {
            asyncExecutor.execute(task);
        } else {
            task.run();
        }
    }
}
