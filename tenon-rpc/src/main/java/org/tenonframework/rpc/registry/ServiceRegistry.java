package org.tenonframework.rpc.registry;

import java.util.List;

/**
 * Service registration and discovery contract for RPC providers and consumers.
 *
 * <p>An implementation can be bound as a Guice singleton (for example by
 * {@code tenon-rpc-registry-etcd}) and is picked up automatically by the gRPC server lifecycle
 * and transport. Empty {@code group} or {@code version} arguments mean "no constraint".</p>
 *
 * @author Tang
 */
public interface ServiceRegistry {

    /**
     * Returns the registry backend name.
     * @return the backend name, for example {@code etcd}
     */
    String name();

    /**
     * Registers a provider instance and keeps it alive until {@link #unregister(ServiceInstance)}.
     * @param instance the instance to register
     */
    void register(ServiceInstance instance);

    /**
     * Removes a previously registered provider instance.
     * @param instance the instance to remove
     */
    void unregister(ServiceInstance instance);

    /**
     * Discovers currently available provider instances for a service.
     *
     * @param service the remote service name
     * @param group the optional group filter, or empty for any
     * @param version the optional version filter, or empty for any
     * @return the matching instances, never {@code null}
     */
    List<ServiceInstance> discover(String service, String group, String version);
}
