package com.example.grpc.server;

import org.tenonframework.app.App;

/**
 * Boots the gRPC provider and publishes its {@code @RpcService} beans to etcd.
 *
 * @author Tang
 */
public class Main {

    /**
     * Application entry point.
     * @param args optional configuration overrides, for example {@code --rpc.grpc.server-port=50052}
     */
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
