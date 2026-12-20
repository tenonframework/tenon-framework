package org.tenonframework.context.event;

import java.util.EventObject;

/**
 * Base class for application events carrying a source and a creation timestamp.
 *
 * @author Tang
 */
public abstract class ApplicationEvent extends EventObject {

    private final long timestamp = System.currentTimeMillis();

    /**
     * Creates a new ApplicationEvent.
     * @param source the source
     */
    protected ApplicationEvent(Object source) {
        super(source);
    }

    /**
     * Returns the time at which this event was created.
     * @return the result
     */
    public long getTimestamp() {
        return timestamp;
    }
}
