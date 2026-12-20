package org.tenonframework.aop.tx;

/**
 * Transaction isolation levels mirroring the JDBC definitions.
 *
 * @author Tang
 */
public enum Isolation {
    DEFAULT,
    READ_UNCOMMITTED,
    READ_COMMITTED,
    REPEATABLE_READ,
    SERIALIZABLE
}
