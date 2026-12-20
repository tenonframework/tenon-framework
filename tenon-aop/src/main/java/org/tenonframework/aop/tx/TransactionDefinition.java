package org.tenonframework.aop.tx;

/**
 * Immutable transaction metadata: propagation, isolation, and read-only flag.
 *
 * @author Tang
 */
public final class TransactionDefinition {

    private final Propagation propagation;
    private final Isolation isolation;
    private final boolean readOnly;

    /**
     * Creates a new TransactionDefinition.
     * @param propagation the propagation
     * @param isolation the isolation
     * @param readOnly the readOnly
     */
    public TransactionDefinition(Propagation propagation, Isolation isolation, boolean readOnly) {
        this.propagation = propagation;
        this.isolation = isolation;
        this.readOnly = readOnly;
    }

    /**
     * Returns the propagation behavior.
     * @return the result
     */
    public Propagation getPropagation() {
        return propagation;
    }

    /**
     * Returns the isolation level.
     * @return the result
     */
    public Isolation getIsolation() {
        return isolation;
    }

    /**
     * Returns whether the transaction is read-only.
     * @return the result
     */
    public boolean isReadOnly() {
        return readOnly;
    }
}
