package org.tenonframework.aop.tx;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.thread.ThreadValue;

/**
 * Template implementation of TransactionManager handling propagation and scoped transaction state.
 *
 * <p>Propagation follows the conventional Spring semantics: {@code REQUIRED} and {@code SUPPORTS}
 * join an existing transaction, {@code MANDATORY} and {@code NEVER} enforce their respective
 * presence/absence preconditions, and {@code REQUIRES_NEW} and {@code NOT_SUPPORTED} suspend the
 * outer transaction and restore it when the inner scope completes. Subclasses whose physical
 * resources are not stack-based can override {@link #doSuspend()} and {@link #doResume(Object)}
 * to detach and reattach suspended resources for {@code NOT_SUPPORTED}.</p>
 *
 * @author Tang
 */
public abstract class AbstractTransactionManager implements TransactionManager {

    private static final Log LOG = LogFactory.getLog(AbstractTransactionManager.class);

    private final ThreadValue<TransactionStatus> current = ThreadValue.newInstance();

    /**
     * Returns a transaction for the given definition.
     * @param definition the definition
     * @return the result
     */
    @Override
    public TransactionStatus getTransaction(TransactionDefinition definition) {
        TransactionStatus active = current.get();
        Propagation propagation = definition.getPropagation();
        if (propagation == null) {
            propagation = Propagation.REQUIRED;
        }

        if (active != null) {
            switch (propagation) {
                case SUPPORTS:
                case MANDATORY:
                case REQUIRED:
                    return join(active);
                case NEVER:
                    throw new IllegalStateException(
                            "Existing transaction found for NEVER propagation");
                case NOT_SUPPORTED:
                    return suspendState((SimpleStatus) active, doSuspend());
                case REQUIRES_NEW:
                    // Physical resources are stacked by subclasses, so only the logical
                    // transaction status is replaced until the inner scope finishes.
                    return begin(definition, suspendState((SimpleStatus) active, null), null);
                default:
                    return join(active);
            }
        }

        if (propagation == Propagation.MANDATORY) {
            throw new IllegalStateException(
                    "No existing transaction found for MANDATORY propagation");
        }
        if (propagation == Propagation.SUPPORTS
                || propagation == Propagation.NOT_SUPPORTED
                || propagation == Propagation.NEVER) {
            return new SimpleStatus(false, null, null, null);
        }
        return begin(definition, null, null);
    }

    /**
     * Commits the current transaction.
     * @param status the status
     */
    @Override
    public void commit(TransactionStatus status) {
        SimpleStatus simple = (SimpleStatus) status;
        if (!simple.isNewTransaction()) {
            restore(simple, false); // Joining scopes keep the outer status; suspended scopes restore it.
            return;
        }
        try {
            if (simple.isRollbackOnly()) {
                doRollback();
            } else {
                doCommit();
            }
        } finally {
            restore(simple, true);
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
            if (simple.joinTarget != null) {
                simple.setRollbackOnly(); // Mark the outer transaction rollback-only.
            }
            restore(simple, false);
            return;
        }
        try {
            doRollback();
        } catch (RuntimeException e) {
            LOG.warn("Rollback failed", e);
        } finally {
            restore(simple, true);
        }
    }

    /**
     * Detaches physical resources of the current transaction for {@code NOT_SUPPORTED}.
     * The default implementation returns {@code null} for managers whose resources are already
     * scoped per thread and cleared by {@link #doCommit()} / {@link #doRollback()}.
     * @return the suspended resources, or {@code null}
     */
    protected Object doSuspend() {
        return null;
    }

    /**
     * Reattaches physical resources previously detached by {@link #doSuspend()}.
     * @param suspended the suspended resources
     */
    protected void doResume(Object suspended) {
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

    private SimpleStatus begin(TransactionDefinition definition, SimpleStatus suspended,
                               Object suspendedResources) {
        doBegin(definition);
        SimpleStatus status = new SimpleStatus(true, null, suspended, suspendedResources);
        current.set(status);
        return status;
    }

    private SimpleStatus join(TransactionStatus current) {
        return new SimpleStatus(false, (SimpleStatus) current, null, null);
    }

    private SimpleStatus suspendState(SimpleStatus active, Object resources) {
        SimpleStatus status = new SimpleStatus(false, null, active, resources);
        current.remove();
        return status;
    }

    private void restore(SimpleStatus simple, boolean owned) {
        if (simple.suspended != null) {
            if (simple.suspendedResources != null) {
                doResume(simple.suspendedResources);
            }
            current.set(simple.suspended);
        } else if (owned) {
            current.remove();
        }
    }

    /**
     * Tenon framework class SimpleStatus.
     *
     * @author Tang
     */
    private static final class SimpleStatus implements TransactionStatus {
        private final boolean newTransaction;
        private final SimpleStatus joinTarget;
        private final SimpleStatus suspended;
        private final Object suspendedResources;
        private boolean rollbackOnly;

        private SimpleStatus(boolean newTransaction, SimpleStatus joinTarget,
                             SimpleStatus suspended, Object suspendedResources) {
            this.newTransaction = newTransaction;
            this.joinTarget = joinTarget;
            this.suspended = suspended;
            this.suspendedResources = suspendedResources;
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
            SimpleStatus target = joinTarget == null ? this : joinTarget;
            target.rollbackOnly = true;
        }

        /**
         * Returns whether the transaction is marked rollback-only.
         * @return the result
         */
        @Override
        public boolean isRollbackOnly() {
            SimpleStatus target = joinTarget == null ? this : joinTarget;
            return target.rollbackOnly;
        }
    }
}
