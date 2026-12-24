package com.example.rpc.grpc;

/**
 * Simple POJO payload carried by the gRPC JSON envelope.
 *
 * @param name the person name
 * @param age the person age
 * @author Tang
 */
public record GreetingRequest(String name, int age) {
}
