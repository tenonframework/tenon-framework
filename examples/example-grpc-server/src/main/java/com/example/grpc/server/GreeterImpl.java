package com.example.grpc.server;

import com.example.grpc.api.Greeter;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.grpc.mark.RpcService;

import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * gRPC provider implementation registered automatically in etcd on startup.
 *
 * @author Tang
 */
@RpcService
public final class GreeterImpl implements Greeter {

    private final String instanceId = "greeter-" + UUID.randomUUID().toString().substring(0, 8);

    @Override
    public String greet(String name) {
        return "Hello, " + name + " from " + instanceId;
    }

    @Override
    public String traceId() {
        String value = RpcContext.get("trace-id");
        return value == null ? "" : value;
    }

    @Override
    public Map<String, String> serverInfo() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("instance", instanceId);
        try {
            info.put("host", InetAddress.getLocalHost().getHostName());
        } catch (Exception e) {
            info.put("host", "unknown");
        }
        return info;
    }
}
