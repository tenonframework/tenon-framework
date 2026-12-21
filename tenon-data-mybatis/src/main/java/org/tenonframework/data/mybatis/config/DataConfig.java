package org.tenonframework.data.mybatis.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates the named datasource entries resolved from the root-level {@code datasource}
 * section of {@code config.yml}.
 *
 * @author Tang
 */
public final class DataConfig {

    private final Map<String, DataSourceConfig> dataSources = new LinkedHashMap<>();

    /**
     * Returns all configured datasources in declaration order.
     * @return the datasource map keyed by name
     */
    public Map<String, DataSourceConfig> getDataSources() {
        return dataSources;
    }

    /**
     * Returns one datasource by name.
     * @param name the datasource name
     * @return the configuration, or {@code null} when absent
     */
    public DataSourceConfig getDataSource(String name) {
        return name == null ? null : dataSources.get(name);
    }

    /**
     * Returns datasources that have a JDBC URL and enabled MyBatis integration.
     * @return the active datasources in declaration order
     */
    public List<DataSourceConfig> getActiveDataSources() {
        List<DataSourceConfig> result = new ArrayList<>();
        for (DataSourceConfig config : dataSources.values()) {
            if (config.isConfigured() && config.getMyBatis().isEnabled()) {
                result.add(config);
            }
        }
        return result;
    }

    /**
     * Returns the primary datasource. An entry marked {@code main: true} wins; otherwise the
     * first active entry is used.
     * @return the primary configuration, or {@code null} when no datasource is active
     */
    public DataSourceConfig getPrimary() {
        List<DataSourceConfig> active = getActiveDataSources();
        if (active.isEmpty()) {
            return null;
        }
        for (DataSourceConfig config : active) {
            if (config.isMain()) {
                return config;
            }
        }
        return active.get(0);
    }

    /**
     * Returns whether at least one datasource is active.
     * @return {@code true} when data access should be activated
     */
    public boolean isActive() {
        return !getActiveDataSources().isEmpty();
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "DataConfig{dataSources=" + dataSources.keySet() + "}";
    }
}
