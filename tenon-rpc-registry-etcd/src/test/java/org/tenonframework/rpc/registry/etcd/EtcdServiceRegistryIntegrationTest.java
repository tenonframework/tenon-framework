package org.tenonframework.rpc.registry.etcd;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.tenonframework.rpc.registry.ServiceInstance;
import org.tenonframework.rpc.registry.etcd.config.EtcdConfiguration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Optional live-etcd integration test. Enabled with {@code TENON_ETCD_TEST=true} while a local
 * etcd server is listening on {@code 127.0.0.1:2379}.
 *
 * @author Tang
 */
@EnabledIfEnvironmentVariable(named = "TENON_ETCD_TEST", matches = "true")
class EtcdServiceRegistryIntegrationTest {

    @Test
    void registerDiscoverAndUnregister() throws InterruptedException {
        EtcdConfiguration config = new EtcdConfiguration();
        config.setPrefix("/tenon/it/" + System.nanoTime());
        config.setTtlSeconds(10);
        try (EtcdServiceRegistry registry = new EtcdServiceRegistry(config)) {
            ServiceInstance first = ServiceInstance.builder()
                    .service("it.Greeter").host("127.0.0.1").port(50051)
                    .group("g1").version("v1").build();
            ServiceInstance second = ServiceInstance.builder()
                    .service("it.Greeter").host("127.0.0.1").port(50052)
                    .group("g2").version("v2").build();
            registry.register(first);
            registry.register(second);

            waitUntil(() -> registry.discover("it.Greeter", "", "").size() == 2);
            assertEquals(2, registry.discover("it.Greeter", "", "").size());
            assertEquals(1, registry.discover("it.Greeter", "g1", "v1").size());
            assertEquals(1, registry.discover("it.Greeter", "g2", "v2").size());
            assertTrue(registry.discover("it.Greeter", "g1", "v2").isEmpty());

            registry.unregister(first);
            waitUntil(() -> registry.discover("it.Greeter", "", "").size() == 1);
            List<ServiceInstance> remaining = registry.discover("it.Greeter", "", "");
            assertEquals(1, remaining.size());
            assertEquals(50052, remaining.get(0).port());
        }
    }

    private static void waitUntil(java.util.function.BooleanSupplier condition)
            throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Condition not met within 5s");
    }
}
