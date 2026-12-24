package org.tenonframework.rpc.registry.etcd;

import org.junit.jupiter.api.Test;
import org.tenonframework.rpc.registry.etcd.config.EtcdConfiguration;
import org.tenonframework.rpc.registry.etcd.config.EtcdConfigLoader;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit checks for {@link EtcdConfigLoader}.
 *
 * @author Tang
 */
class EtcdConfigLoaderTest {

    @Test
    void defaultsWhenSectionMissing() {
        EtcdConfiguration config = EtcdConfigLoader.from(null);
        assertTrue(config.isEnabled());
        assertEquals(Collections.singleton("http://127.0.0.1:2379"), config.getEndpoints());
        assertEquals("/tenon/rpc", config.getPrefix());
        assertEquals(15, config.getTtlSeconds());
        assertEquals(3000, config.getConnectTimeoutMillis());
    }

    @Test
    void readsRpcEtcdSection() {
        Map<String, Object> etcd = new LinkedHashMap<>();
        etcd.put("enabled", true);
        etcd.put("endpoints", Arrays.asList("http://10.0.0.1:2379", "http://10.0.0.2:2379"));
        etcd.put("prefix", "tenon/services/");
        etcd.put("ttl-seconds", "30");
        etcd.put("connect-timeout-millis", 1500);
        etcd.put("refresh-interval-seconds", 2);
        Map<String, Object> rpc = new LinkedHashMap<>();
        rpc.put("etcd", etcd);

        EtcdConfiguration config = EtcdConfigLoader.from(rpc);
        assertEquals(2, config.getEndpoints().size());
        assertEquals("/tenon/services", config.getPrefix());
        assertEquals(30, config.getTtlSeconds());
        assertEquals(1500, config.getConnectTimeoutMillis());
        assertEquals(2, config.getRefreshIntervalSeconds());
    }

    @Test
    void honorsDisabledFlag() {
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("enabled", false);
        EtcdConfiguration config = EtcdConfigLoader.from(section);
        assertFalse(config.isEnabled());
    }
}
