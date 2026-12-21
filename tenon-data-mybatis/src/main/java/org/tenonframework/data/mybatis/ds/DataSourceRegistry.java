package org.tenonframework.data.mybatis.ds;

import javax.sql.DataSource;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registry of all configured datasources, keyed by their configuration names.
 *
 * @author Tang
 */
public final class DataSourceRegistry {

    private final Map<String, DataSource> dataSources;
    private final String primaryName;

    /**
     * Creates a registry.
     * @param dataSources the datasources keyed by name
     * @param primaryName the primary datasource name
     */
    public DataSourceRegistry(Map<String, DataSource> dataSources, String primaryName) {
        this.dataSources = new LinkedHashMap<>(dataSources);
        this.primaryName = primaryName;
    }

    /**
     * Returns a datasource by name.
     * @param name the datasource name
     * @return the datasource, or {@code null} when absent
     */
    public DataSource get(String name) {
        return dataSources.get(name);
    }

    /**
     * Returns the primary datasource.
     * @return the primary datasource, or {@code null} when absent
     */
    public DataSource primary() {
        return dataSources.get(primaryName);
    }

    /**
     * Returns the primary datasource name.
     * @return the name
     */
    public String primaryName() {
        return primaryName;
    }

    /**
     * Returns all registered datasources.
     * @return an unmodifiable map
     */
    public Map<String, DataSource> all() {
        return Collections.unmodifiableMap(dataSources);
    }
}
