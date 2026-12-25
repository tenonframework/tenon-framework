package com.example.proto.server;

import org.tenonframework.app.App;

/**
 * Boots the protobuf gRPC provider and publishes its {@code BindableService} to etcd.
 *
 * @author Tang
 */
public class Main {

    /**
     * Application entry point.
     * @param args optional configuration overrides, for example {@code --rpc.grpc.server-port=50062}
     */
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
