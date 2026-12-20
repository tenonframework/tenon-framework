package org.tenonframework.aop.aspect;

/**
 * Thrown when the current subject lacks a required role.
 *
 * @author Tang
 */
public class AccessDeniedException extends RuntimeException {

    /**
     * Creates a new AccessDeniedException.
     * @param message the message
     */
    public AccessDeniedException(String message) {
        super(message);
    }
}
