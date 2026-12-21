package org.tenonframework.data.mybatis;

import com.google.inject.AbstractModule;
import org.apache.ibatis.session.SqlSessionFactory;
import org.tenonframework.aop.tx.TransactionManager;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.data.mybatis.config.DataConfig;
import org.tenonframework.data.mybatis.config.DataSourceConfig;
import org.tenonframework.data.mybatis.ds.DataSourceFactory;
import org.tenonframework.data.mybatis.ds.DataSourceRegistry;
import org.tenonframework.data.mybatis.mapper.MapperProxy;
import org.tenonframework.data.mybatis.mapper.MapperScanner;
import org.tenonframework.data.mybatis.session.SqlSessionFactoryBuilder;
import org.tenonframework.data.mybatis.session.SqlSessionFactoryRegistry;
import org.tenonframework.data.mybatis.tx.MyBatisTransactionManager;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Guice module that wires MyBatis into the Tenon container: one datasource and
 * {@link SqlSessionFactory} per active configuration, a transaction manager spanning all of
 * them, and all discovered mapper interfaces.
 *
 * @author Tang
 */
public final class MyBatisModule extends AbstractModule {

    private static final Log LOG = LogFactory.getLog(MyBatisModule.class);

    private final DataConfig config;

    /**
     * Creates a new MyBatis module.
     * @param config the data configuration
     */
    public MyBatisModule(DataConfig config) {
        this.config = config;
    }

    /**
     * Configures MyBatis bindings.
     */
    @Override
    @SuppressWarnings("unchecked")
    protected void configure() {
        List<DataSourceConfig> active = config.getActiveDataSources();
        DataSourceConfig primary = config.getPrimary();
        if (primary == null) {
            throw new IllegalStateException("No active datasource configured");
        }

        Map<String, DataSource> dataSources = new LinkedHashMap<>();
        Map<String, SqlSessionFactory> factories = new LinkedHashMap<>();
        for (DataSourceConfig source : active) {
            DataSource dataSource = DataSourceFactory.create(source);
            SqlSessionFactory factory = new SqlSessionFactoryBuilder().build(source, dataSource);
            dataSources.put(source.getName(), dataSource);
            factories.put(source.getName(), factory);
        }

        bind(DataSource.class).toInstance(dataSources.get(primary.getName()));
        bind(SqlSessionFactory.class).toInstance(factories.get(primary.getName()));
        bind(DataSourceRegistry.class).toInstance(
                new DataSourceRegistry(dataSources, primary.getName()));
        bind(SqlSessionFactoryRegistry.class).toInstance(
                new SqlSessionFactoryRegistry(factories, primary.getName()));
        bind(TransactionManager.class).toInstance(new MyBatisTransactionManager(factories));

        Map<Class<?>, String> mapperOwners = resolveMapperOwners(active, primary);
        for (Map.Entry<Class<?>, String> entry : mapperOwners.entrySet()) {
            bindMapper((Class<Object>) entry.getKey(), factories.get(entry.getValue()),
                    entry.getValue());
        }

        LOG.info("MyBatis module configured with " + factories.size() + " datasource(s), primary='"
                + primary.getName() + "', " + mapperOwners.size() + " mapper bean(s)");
    }

    /**
     * Resolves which datasource owns each mapper bean. A mapper declared by several datasources
     * is bound to the primary one when possible; otherwise the first declaration wins.
     */
    private Map<Class<?>, String> resolveMapperOwners(List<DataSourceConfig> active,
                                                      DataSourceConfig primary) {
        Map<Class<?>, String> owners = new LinkedHashMap<>();
        for (DataSourceConfig source : active) {
            Set<Class<?>> mappers = new MapperScanner().scan(
                    source.getMyBatis().getMapperPackages().toArray(new String[0]));
            for (Class<?> mapper : mappers) {
                String existing = owners.get(mapper);
                if (existing == null) {
                    owners.put(mapper, source.getName());
                    continue;
                }
                if (source.getName().equals(primary.getName())
                        && !existing.equals(primary.getName())) {
                    LOG.warn("Mapper " + mapper.getName()
                            + " is declared by multiple datasources; binding it to primary '"
                            + primary.getName() + "'");
                    owners.put(mapper, source.getName());
                } else if (!existing.equals(source.getName())) {
                    LOG.debug("Mapper " + mapper.getName() + " already bound to datasource '"
                            + existing + "'; skip '" + source.getName() + "'");
                }
            }
        }
        return owners;
    }

    /**
     * Binds a single mapper interface to a proxy bean for one datasource.
     */
    private <T> void bindMapper(Class<T> mapperInterface, SqlSessionFactory factory,
                                String datasourceName) {
        MapperProxy<T> handler = new MapperProxy<>(datasourceName, factory, mapperInterface);
        T proxy = (T) Proxy.newProxyInstance(
                mapperInterface.getClassLoader(),
                new Class<?>[]{mapperInterface},
                handler);
        bind(mapperInterface).toInstance(proxy);
    }
}
