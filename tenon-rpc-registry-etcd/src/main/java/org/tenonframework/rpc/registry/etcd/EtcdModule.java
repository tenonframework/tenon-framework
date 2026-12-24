package org.tenonframework.rpc.registry.etcd;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;
import org.tenonframework.rpc.registry.ServiceRegistry;
import org.tenonframework.rpc.registry.etcd.config.EtcdConfiguration;
import org.tenonframework.rpc.registry.etcd.config.EtcdConfigLoader;

/**
 * Guice module contributing the etcd service registry when {@code rpc.etcd.enabled} is true.
 *
 * @author Tang
 */
public final class EtcdModule extends AbstractModule {

    /**
     * Creates a new EtcdModule.
     */
    public EtcdModule() {
    }

    @Override
    protected void configure() {
        EtcdConfiguration config = EtcdConfigLoader.load();
        bind(EtcdConfiguration.class).toInstance(config);
        if (!config.isEnabled()) {
            return;
        }
        bind(EtcdServiceRegistry.class).in(Scopes.SINGLETON);
        bind(ServiceRegistry.class).to(EtcdServiceRegistry.class);
    }
}
