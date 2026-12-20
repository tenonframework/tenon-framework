package org.tenonframework.aop.tx;

/**
 * Handle representing the current transaction and its rollback state.
 *
 * @author Tang
 */
public interface TransactionStatus {

    /**
     * Returns whether this is a new physical transaction.
     * @return the result
     */
    boolean isNewTransaction();

    /**
     * Marks the current transaction for rollback only.
     */
    void setRollbackOnly();

    /**
     * Returns whether the transaction is marked rollback-only.
     * @return the result
     */
    boolean isRollbackOnly();
}
