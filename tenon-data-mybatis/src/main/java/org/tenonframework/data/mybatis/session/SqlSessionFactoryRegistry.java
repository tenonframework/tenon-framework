package org.tenonframework.data.mybatis.session;

import org.apache.ibatis.session.SqlSessionFactory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registry of all configured MyBatis factories, keyed by datasource name.
 *
 * @author Tang
 */
public final class SqlSessionFactoryRegistry {

    private final Map<String, SqlSessionFactory> factories;
    private final String primaryName;

    /**
     * Creates a registry.
     * @param factories the factories keyed by datasource name
     * @param primaryName the primary datasource name
     */
    public SqlSessionFactoryRegistry(Map<String, SqlSessionFactory> factories, String primaryName) {
        this.factories = new LinkedHashMap<>(factories);
        this.primaryName = primaryName;
    }

    /**
     * Returns a factory by datasource name.
     * @param name the datasource name
     * @return the factory, or {@code null} when absent
     */
    public SqlSessionFactory get(String name) {
        return factories.get(name);
    }

    /**
     * Returns the primary factory.
     * @return the primary factory, or {@code null} when absent
     */
    public SqlSessionFactory primary() {
        return factories.get(primaryName);
    }

    /**
     * Returns the primary datasource name.
     * @return the name
     */
    public String primaryName() {
        return primaryName;
    }

    /**
     * Returns all registered factories.
     * @return an unmodifiable map
     */
    public Map<String, SqlSessionFactory> all() {
        return Collections.unmodifiableMap(factories);
    }
}
