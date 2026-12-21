package org.tenonframework.data.mybatis.ds;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.data.mybatis.config.DataSourceConfig;

import javax.sql.DataSource;

/**
 * Builds a HikariCP {@link DataSource} from Tenon configuration.
 *
 * @author Tang
 */
public final class DataSourceFactory {

    private static final Log LOG = LogFactory.getLog(DataSourceFactory.class);

    private DataSourceFactory() {
    }

    /**
     * Creates a pooled datasource.
     * @param config the datasource configuration
     * @return the datasource
     */
    public static DataSource create(DataSourceConfig config) {
        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName(config.getPoolName());
        if (config.getDriver() != null && !config.getDriver().isEmpty()) {
            hikari.setDriverClassName(config.getDriver());
        }
        hikari.setJdbcUrl(config.getUrl());
        hikari.setUsername(config.getUsername());
        hikari.setPassword(config.getPassword());
        hikari.setMaximumPoolSize(config.getMaximumPoolSize());
        hikari.setMinimumIdle(config.getMinimumIdle());
        hikari.setConnectionTimeout(config.getConnectionTimeout());
        hikari.setIdleTimeout(config.getIdleTimeout());
        hikari.setMaxLifetime(config.getMaxLifetime());
        LOG.info("Created HikariCP datasource '" + config.getName() + "' ("
                + config.getPoolName() + ") for " + config.getUrl());
        return new HikariDataSource(hikari);
    }
}
