package com.example.proto.client;

import org.tenonframework.app.App;

/**
 * Boots the HTTP gateway on {@code app.port} (default 8084) backed by the protobuf
 * {@code example.proto.Greeter} service discovered through etcd.
 *
 * @author Tang
 */
public class Main {

    /**
     * Application entry point.
     * @param args optional configuration overrides, for example {@code --rpc.etcd.endpoints=http://127.0.0.1:2379}
     */
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
