package org.tenonframework.aop.tx;

/**
 * SPI for beginning, committing, and rolling back transactions.
 *
 * @author Tang
 */
public interface TransactionManager {

    /**
     * Returns a transaction for the given definition.
     * @param definition the definition
     * @return the result
     */
    TransactionStatus getTransaction(TransactionDefinition definition);

    /**
     * Commits the current transaction.
     * @param status the status
     */
    void commit(TransactionStatus status);

    /**
     * Rolls back the current transaction.
     * @param status the status
     */
    void rollback(TransactionStatus status);
}
