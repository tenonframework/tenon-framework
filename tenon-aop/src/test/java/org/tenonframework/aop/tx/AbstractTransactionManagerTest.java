package org.tenonframework.aop.tx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for transaction propagation semantics.
 *
 * @author Tang
 */
class AbstractTransactionManagerTest {

    @Test
    void neverPropagationRequiresNoExistingTransaction() {
        RecordingManager manager = new RecordingManager();
        TransactionStatus status = manager.getTransaction(definition(Propagation.NEVER));
        assertFalse(status.isNewTransaction());
        manager.commit(status);
        assertEquals(0, manager.begins);

        TransactionStatus outer = manager.getTransaction(definition(Propagation.REQUIRED));
        assertThrows(IllegalStateException.class,
                () -> manager.getTransaction(definition(Propagation.NEVER)));
        manager.commit(outer);
        assertEquals(1, manager.begins);
    }

    @Test
    void mandatoryPropagationRequiresExistingTransaction() {
        RecordingManager manager = new RecordingManager();
        assertThrows(IllegalStateException.class,
                () -> manager.getTransaction(definition(Propagation.MANDATORY)));

        TransactionStatus outer = manager.getTransaction(definition(Propagation.REQUIRED));
        TransactionStatus joined = manager.getTransaction(definition(Propagation.MANDATORY));
        assertFalse(joined.isNewTransaction());
        manager.commit(joined);
        assertEquals(0, manager.commits, "joined scope must not commit the outer transaction");
        manager.commit(outer);
        assertEquals(1, manager.commits);
    }

    @Test
    void requiresNewSuspendsAndRestoresOuterTransaction() {
        RecordingManager manager = new RecordingManager();
        TransactionStatus outer = manager.getTransaction(definition(Propagation.REQUIRED));
        TransactionStatus inner = manager.getTransaction(definition(Propagation.REQUIRES_NEW));
        assertTrue(inner.isNewTransaction());
        assertEquals(2, manager.begins);
        manager.commit(inner);
        assertEquals(1, manager.commits);

        TransactionStatus resumed = manager.getTransaction(definition(Propagation.REQUIRED));
        assertFalse(resumed.isNewTransaction(), "outer transaction must be restored");
        manager.commit(resumed);
        manager.commit(outer);
        assertEquals(2, manager.commits);
        assertEquals(0, manager.rollbacks);
    }

    @Test
    void notSupportedDetachesAndRestoresOuterResources() {
        RecordingManager manager = new RecordingManager();
        TransactionStatus outer = manager.getTransaction(definition(Propagation.REQUIRED));
        TransactionStatus inner = manager.getTransaction(definition(Propagation.NOT_SUPPORTED));
        assertFalse(inner.isNewTransaction());
        assertEquals(1, manager.suspends);
        assertEquals(1, manager.begins);
        manager.commit(inner);
        assertEquals(1, manager.resumes);
        TransactionStatus resumed = manager.getTransaction(definition(Propagation.REQUIRED));
        assertFalse(resumed.isNewTransaction(), "outer transaction must be restored");
        manager.commit(resumed);
        manager.commit(outer);
        assertEquals(1, manager.commits);
    }

    @Test
    void joinedRollbackOnlyPropagatesToOuterTransaction() {
        RecordingManager manager = new RecordingManager();
        TransactionStatus outer = manager.getTransaction(definition(Propagation.REQUIRED));
        TransactionStatus joined = manager.getTransaction(definition(Propagation.SUPPORTS));
        manager.rollback(joined);
        assertTrue(outer.isRollbackOnly());
        manager.commit(outer);
        assertEquals(1, manager.rollbacks);
        assertEquals(0, manager.commits);
    }

    @Test
    void commitFailureDoesNotTriggerSecondRollback() {
        RecordingManager manager = new RecordingManager();
        manager.failCommit = true;
        TransactionStatus status = manager.getTransaction(definition(Propagation.REQUIRED));
        assertThrows(IllegalStateException.class, () -> manager.commit(status));
        assertEquals(0, manager.rollbacks);
    }

    private static TransactionDefinition definition(Propagation propagation) {
        return new TransactionDefinition(propagation, Isolation.DEFAULT, false);
    }

    private static final class RecordingManager extends AbstractTransactionManager {
        private int begins;
        private int commits;
        private int rollbacks;
        private int suspends;
        private int resumes;
        private boolean failCommit;

        @Override
        protected void doBegin(TransactionDefinition definition) {
            begins++;
        }

        @Override
        protected void doCommit() {
            if (failCommit) {
                throw new IllegalStateException("commit failed");
            }
            commits++;
        }

        @Override
        protected void doRollback() {
            rollbacks++;
        }

        @Override
        protected Object doSuspend() {
            suspends++;
            return "resources";
        }

        @Override
        protected void doResume(Object suspended) {
            resumes++;
            assertEquals("resources", suspended);
        }
    }
}
