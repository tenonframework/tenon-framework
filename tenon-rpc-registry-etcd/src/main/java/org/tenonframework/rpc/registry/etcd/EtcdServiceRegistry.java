package org.tenonframework.rpc.registry.etcd;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.ClientBuilder;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.Lease;
import io.etcd.jetcd.Watch;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.lease.LeaseGrantResponse;
import io.etcd.jetcd.lease.LeaseKeepAliveResponse;
import io.etcd.jetcd.options.GetOption;
import io.etcd.jetcd.options.PutOption;
import io.etcd.jetcd.options.WatchOption;
import io.etcd.jetcd.support.CloseableClient;
import io.etcd.jetcd.watch.WatchEvent;
import io.etcd.jetcd.watch.WatchResponse;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PreDestroy;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.rpc.registry.ServiceInstance;
import org.tenonframework.rpc.registry.ServiceRegistry;
import org.tenonframework.rpc.registry.etcd.config.EtcdConfiguration;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * etcd v3 backed {@link ServiceRegistry} with lease keep-alive, watch and periodic convergence.
 *
 * <p>Keys are stored under {@code <prefix>/<service>/<host>:<port>} with JSON values describing the
 * instance. Each registration acquires its own lease and keeps it alive until shutdown or
 * {@link #unregister(ServiceInstance)}, after which the key disappears automatically.</p>
 *
 * @author Tang
 */
public final class EtcdServiceRegistry implements ServiceRegistry, AutoCloseable {

    private static final Log LOG = LogFactory.getLog(EtcdServiceRegistry.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final EtcdConfiguration config;
    private final Client client;
    private final KV kv;
    private final Lease lease;
    private final Watch watch;
    private final ByteSequence prefixKey;
    private final Map<String, Map<String, ServiceInstance>> cache = new ConcurrentHashMap<>();
    private final Map<String, LeaseHandle> leases = new ConcurrentHashMap<>();
    private final ScheduledExecutorService refresher;
    private volatile Watch.Watcher watcher;

    /**
     * Creates and initializes the etcd registry.
     * @param config the resolved etcd configuration
     */
    @Inject
    public EtcdServiceRegistry(EtcdConfiguration config) {
        this.config = config;
        this.prefixKey = bytes(config.getPrefix() + "/");
        ClientBuilder builder = Client.builder()
                .endpoints(config.getEndpoints().toArray(new String[0]))
                .connectTimeout(Duration.ofMillis(config.getConnectTimeoutMillis()))
                .waitForReady(false);
        if (!config.getUser().isEmpty()) {
            builder.user(bytes(config.getUser()));
            builder.password(bytes(config.getPassword()));
        }
        this.client = builder.build();
        this.kv = client.getKVClient();
        this.lease = client.getLeaseClient();
        this.watch = client.getWatchClient();
        this.refresher = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "tenon-etcd-refresh");
            thread.setDaemon(true);
            return thread;
        });
        long revision = refresh();
        startWatch(revision + 1);
        refresher.scheduleWithFixedDelay(this::refreshSafe,
                config.getRefreshIntervalSeconds(), config.getRefreshIntervalSeconds(), TimeUnit.SECONDS);
        LOG.info("Tenon etcd registry connected to " + config.getEndpoints()
                + " (prefix=" + config.getPrefix() + ")");
    }

    @Override
    public String name() {
        return "etcd";
    }

    @Override
    public void register(ServiceInstance instance) {
        String key = keyOf(instance);
        LeaseHandle handle = leases.get(key);
        if (handle != null) {
            unregister(instance);
        }
        try {
            LeaseGrantResponse grant = lease.grant(config.getTtlSeconds())
                    .get(config.getConnectTimeoutMillis(), TimeUnit.MILLISECONDS);
            long leaseId = grant.getID();
            CloseableClient keepAlive = lease.keepAlive(leaseId, new StreamObserver<LeaseKeepAliveResponse>() {
                @Override
                public void onNext(LeaseKeepAliveResponse value) {
                }

                @Override
                public void onError(Throwable t) {
                    LOG.warn("etcd lease keep-alive failed for " + key + ": " + t.getMessage());
                }

                @Override
                public void onCompleted() {
                }
            });
            kv.put(bytes(key), encode(instance), PutOption.builder().withLeaseId(leaseId).build())
                    .get(config.getConnectTimeoutMillis(), TimeUnit.MILLISECONDS);
            leases.put(key, new LeaseHandle(leaseId, keepAlive));
            cacheInstance(instance);
            LOG.info("Registered " + instance + " under " + key);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to register " + instance + " in etcd", e);
        }
    }

    @Override
    public void unregister(ServiceInstance instance) {
        String key = keyOf(instance);
        LeaseHandle handle = leases.remove(key);
        try {
            if (handle != null) {
                handle.keepAlive.close();
            }
            kv.delete(bytes(key)).get(config.getConnectTimeoutMillis(), TimeUnit.MILLISECONDS);
            if (handle != null) {
                lease.revoke(handle.leaseId).get(config.getConnectTimeoutMillis(), TimeUnit.MILLISECONDS);
            }
        } catch (Exception e) {
            LOG.warn("Failed to unregister " + key + " from etcd: " + e.getMessage());
        }
        evict(key);
    }

    @Override
    public List<ServiceInstance> discover(String service, String group, String version) {
        Map<String, ServiceInstance> byId = cache.get(service);
        if (byId == null || byId.isEmpty()) {
            return Collections.emptyList();
        }
        List<ServiceInstance> result = new ArrayList<>();
        for (ServiceInstance instance : byId.values()) {
            if (group != null && !group.isEmpty() && !group.equals(instance.group())) {
                continue;
            }
            if (version != null && !version.isEmpty() && !version.equals(instance.version())) {
                continue;
            }
            result.add(instance);
        }
        return result;
    }

    /**
     * Returns the configured prefix used for service keys.
     * @return the prefix
     */
    public String prefix() {
        return config.getPrefix();
    }

    /**
     * Closes the watch, refresh task and etcd client on application shutdown.
     */
    @PreDestroy
    @Override
    public void close() {
        refresher.shutdownNow();
        Watch.Watcher current = watcher;
        if (current != null) {
            current.close();
        }
        for (LeaseHandle handle : leases.values()) {
            try {
                handle.keepAlive.close();
            } catch (Exception e) {
                LOG.debug("Failed to close etcd keep-alive: " + e.getMessage());
            }
        }
        leases.clear();
        client.close();
    }

    private long refresh() {
        try {
            GetResponse response = kv.get(prefixKey, GetOption.builder().isPrefix(true).build())
                    .get(config.getConnectTimeoutMillis(), TimeUnit.MILLISECONDS);
            Map<String, Map<String, ServiceInstance>> next = new LinkedHashMap<>();
            for (io.etcd.jetcd.KeyValue entry : response.getKvs()) {
                ServiceInstance instance = decode(entry.getValue());
                if (instance != null) {
                    next.computeIfAbsent(instance.service(), k -> new LinkedHashMap<>())
                            .put(instance.id(), instance);
                }
            }
            // Replace per-service snapshots atomically so discover() never observes an empty
            // cache during a refresh or loses entries written by the watch listener.
            cache.keySet().removeIf(service -> !next.containsKey(service));
            for (Map.Entry<String, Map<String, ServiceInstance>> entry : next.entrySet()) {
                cache.put(entry.getKey(), new ConcurrentHashMap<>(entry.getValue()));
            }
            return response.getHeader().getRevision();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load service entries from etcd", e);
        }
    }

    private void refreshSafe() {
        try {
            refresh();
        } catch (RuntimeException e) {
            LOG.warn("etcd registry refresh failed: " + e.getMessage());
        }
    }

    private void startWatch(long revision) {
        watcher = watch.watch(prefixKey,
                WatchOption.builder().isPrefix(true).withRevision(revision).build(),
                new Watch.Listener() {
                    @Override
                    public void onNext(WatchResponse response) {
                        for (WatchEvent event : response.getEvents()) {
                            String key = event.getKeyValue().getKey().toString(StandardCharsets.UTF_8);
                            if (event.getEventType() == WatchEvent.EventType.DELETE) {
                                evict(key);
                            } else if (event.getEventType() == WatchEvent.EventType.PUT) {
                                ServiceInstance instance = decode(event.getKeyValue().getValue());
                                if (instance != null) {
                                    cacheInstance(instance);
                                }
                            }
                        }
                    }

                    @Override
                    public void onError(Throwable throwable) {
                        LOG.warn("etcd registry watch error: " + throwable.getMessage());
                    }

                    @Override
                    public void onCompleted() {
                    }
                });
    }

    private void cacheInstance(ServiceInstance instance) {
        cache.computeIfAbsent(instance.service(), k -> new ConcurrentHashMap<>())
                .put(instance.id(), instance);
    }

    private void evict(String key) {
        String remainder = key.startsWith(config.getPrefix() + "/")
                ? key.substring(config.getPrefix().length() + 1) : "";
        int slash = remainder.lastIndexOf('/');
        if (slash < 1) {
            return;
        }
        String service = remainder.substring(0, slash);
        String id = remainder.substring(slash + 1);
        Map<String, ServiceInstance> byId = cache.get(service);
        if (byId != null) {
            byId.remove(id);
            if (byId.isEmpty()) {
                cache.remove(service, byId);
            }
        }
    }

    private String keyOf(ServiceInstance instance) {
        return config.getPrefix() + "/" + instance.service() + "/" + instance.id();
    }

    private static ByteSequence bytes(String text) {
        return ByteSequence.from(text, StandardCharsets.UTF_8);
    }

    private static ByteSequence encode(ServiceInstance instance) {
        InstanceRecord record = new InstanceRecord();
        record.service = instance.service();
        record.host = instance.host();
        record.port = instance.port();
        record.group = instance.group();
        record.version = instance.version();
        record.metadata = new LinkedHashMap<>(instance.metadata());
        try {
            return bytes(MAPPER.writeValueAsString(record));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize service instance", e);
        }
    }

    private static ServiceInstance decode(ByteSequence value) {
        try {
            InstanceRecord record = MAPPER.readValue(value.toString(StandardCharsets.UTF_8), InstanceRecord.class);
            return ServiceInstance.builder()
                    .service(record.service)
                    .host(record.host)
                    .port(record.port)
                    .group(record.group)
                    .version(record.version)
                    .metadata(record.metadata)
                    .build();
        } catch (Exception e) {
            LOG.warn("Skipping invalid etcd service record: " + e.getMessage());
            return null;
        }
    }

    private static final class LeaseHandle {
        private final long leaseId;
        private final CloseableClient keepAlive;

        private LeaseHandle(long leaseId, CloseableClient keepAlive) {
            this.leaseId = leaseId;
            this.keepAlive = keepAlive;
        }
    }

    /**
     * JSON payload stored under each etcd service key.
     *
     * @author Tang
     */
    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    public static final class InstanceRecord {
        /**
         * Remote service name.
         */
        private String service;
        /**
         * Advertised host.
         */
        private String host;
        /**
         * Advertised port.
         */
        private int port;
        /**
         * Optional service group.
         */
        private String group;
        /**
         * Optional service version.
         */
        private String version;
        /**
         * Optional instance metadata.
         */
        private Map<String, String> metadata = new LinkedHashMap<>();
    }
}
