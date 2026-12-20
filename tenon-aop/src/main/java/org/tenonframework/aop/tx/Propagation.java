package org.tenonframework.aop.tx;

/**
 * Transaction propagation behaviors.
 *
 * @author Tang
 */
public enum Propagation {
    REQUIRED,
    REQUIRES_NEW,
    SUPPORTS,
    MANDATORY,
    NEVER,
    NOT_SUPPORTED
}
