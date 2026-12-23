package org.tenonframework.aop.tx;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.thread.ThreadValue;

/**
 * Template implementation of TransactionManager handling propagation and scoped transaction state.
 *
 * @author Tang
 */
public abstract class AbstractTransactionManager implements TransactionManager {

    private static final Log LOG = LogFactory.getLog(AbstractTransactionManager.class);

    private static final ThreadValue<TransactionStatus> CURRENT = ThreadValue.newInstance();

    /**
     * Returns a transaction for the given definition.
     * @param definition the definition
     * @return the result
     */
    @Override
    public TransactionStatus getTransaction(TransactionDefinition definition) {
        TransactionStatus current = CURRENT.get();
        Propagation propagation = definition.getPropagation();

        if (current != null) {
            switch (propagation) {
                case SUPPORTS:
                case MANDATORY:
                    return new SimpleStatus(false, current.isRollbackOnly());
                case NOT_SUPPORTED:
                case NEVER:
                    return new SimpleStatus(false, false);
                case REQUIRES_NEW:
                    // Suspend the current transaction; subclasses may override to save suspended resources.
                    CURRENT.remove();
                    break;
                case REQUIRED:
                default:
                    return new SimpleStatus(false, current.isRollbackOnly());
            }
        }

        if (propagation == Propagation.NEVER) {
            throw new IllegalStateException("Existing transaction required by NEVER propagation");
        }
        doBegin(definition);
        SimpleStatus status = new SimpleStatus(true, false);
        CURRENT.set(status);
        return status;
    }

    /**
     * Commits the current transaction.
     * @param status the status
     */
    @Override
    public void commit(TransactionStatus status) {
        SimpleStatus simple = (SimpleStatus) status;
        if (!simple.isNewTransaction()) {
            return; // Join the outer transaction, which will be committed by its owner.
        }
        try {
            if (simple.isRollbackOnly()) {
                doRollback();
            } else {
                doCommit();
            }
        } finally {
            CURRENT.remove();
        }
    }

    /**
     * Rolls back the current transaction.
     * @param status the status
     */
    @Override
    public void rollback(TransactionStatus status) {
        SimpleStatus simple = (SimpleStatus) status;
        if (!simple.isNewTransaction()) {
            simple.setRollbackOnly(); // Mark the outer transaction as rollback-only.
            return;
        }
        try {
            doRollback();
        } catch (RuntimeException e) {
            LOG.warn("Rollback failed", e);
        } finally {
            CURRENT.remove();
        }
    }

    /**
     * Begins a physical transaction; implemented by subclasses.
     * @param definition the definition
     */
    protected abstract void doBegin(TransactionDefinition definition);

    /**
     * Commits the physical transaction; implemented by subclasses.
     */
    protected abstract void doCommit();

    /**
     * Rolls back the physical transaction; implemented by subclasses.
     */
    protected abstract void doRollback();

    /**
     * Tenon framework class SimpleStatus.
     *
     * @author Tang
     */
    private static final class SimpleStatus implements TransactionStatus {
        private final boolean newTransaction;
        private boolean rollbackOnly;

        /**
         * Creates a new SimpleStatus.
         * @param newTransaction the newTransaction
         * @param rollbackOnly the rollbackOnly
         */
        private SimpleStatus(boolean newTransaction, boolean rollbackOnly) {
            this.newTransaction = newTransaction;
            this.rollbackOnly = rollbackOnly;
        }

        /**
         * Returns whether this is a new physical transaction.
         * @return the result
         */
        @Override
        public boolean isNewTransaction() {
            return newTransaction;
        }

        /**
         * Marks the current transaction for rollback only.
         */
        @Override
        public void setRollbackOnly() {
            this.rollbackOnly = true;
        }

        /**
         * Returns whether the transaction is marked rollback-only.
         * @return the result
         */
        @Override
        public boolean isRollbackOnly() {
            return rollbackOnly;
        }
    }
}
