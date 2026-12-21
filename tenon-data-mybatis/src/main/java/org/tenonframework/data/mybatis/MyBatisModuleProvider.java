package org.tenonframework.data.mybatis;

import com.google.inject.Module;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.data.mybatis.config.DataConfig;
import org.tenonframework.data.mybatis.config.DataConfigLoader;
import org.tenonframework.data.mybatis.config.DataSourceConfig;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates MyBatis integration when a valid datasource is
 * configured. When no datasource URL is present, an empty module is contributed so the
 * application can still boot without a database.
 *
 * @author Tang
 */
public final class MyBatisModuleProvider implements TenonModuleProvider {

    private static final Log LOG = LogFactory.getLog(MyBatisModuleProvider.class);

    /**
     * Creates the contributed Guice module.
     * @return the module
     */
    @Override
    public Module getModule() {
        DataConfig data = DataConfigLoader.load();
        if (data.isActive()) {
            DataSourceConfig primary = data.getPrimary();
            LOG.info("MyBatis integration enabled with " + data.getActiveDataSources().size()
                    + " datasource(s), primary='" + primary.getName() + "'");
            return new MyBatisModule(data);
        }
        LOG.info("MyBatis integration skipped (no active datasource configured)");
        return new Module() {
            /**
             * Configures no bindings.
             * @param binder the binder
             */
            @Override
            public void configure(com.google.inject.Binder binder) {
                // No-op: keep the module contribution valid without a datasource.
            }
        };
    }

    /**
     * Returns the provider order.
     * @return the order
     */
    @Override
    public int order() {
        return 100;
    }
}
