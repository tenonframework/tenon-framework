package com.example.rpc.grpc;

/**
 * Tenon component receiving an automatic {@link org.tenonframework.rpc.mark.Remote} proxy.
 *
 * @author Tang
 */
public final class GreeterConsumer {

    private Greeter greeter;

    /**
     * Returns the injected remote proxy.
     * @return the greeter
     */
    public Greeter greeter() {
        return greeter;
    }
}
