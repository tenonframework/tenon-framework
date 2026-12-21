package org.tenonframework.data.mybatis.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MyBatis configuration mapped from the {@code mybatis} section nested under a named
 * root-level {@code datasource} entry in {@code config.yml}.
 *
 * @author Tang
 */
public final class MyBatisConfig {

    private final List<String> mapperPackages = new ArrayList<>();
    private final List<String> mapperLocations = new ArrayList<>();
    private final List<String> typeAliasesPackages = new ArrayList<>();
    private final Map<String, String> settings = new LinkedHashMap<>();
    private boolean mapUnderscoreToCamelCase = true;
    private boolean enabled = true;

    /**
     * Returns the packages scanned for mapper interfaces.
     * @return the mapperPackages
     */
    public List<String> getMapperPackages() {
        return mapperPackages;
    }

    /**
     * Returns the XML mapper resource patterns, for example {@code classpath:mapper/*.xml}.
     * @return the mapperLocations
     */
    public List<String> getMapperLocations() {
        return mapperLocations;
    }

    /**
     * Returns the packages scanned for type aliases.
     * @return the typeAliasesPackages
     */
    public List<String> getTypeAliasesPackages() {
        return typeAliasesPackages;
    }

    /**
     * Returns the additional MyBatis settings.
     * @return the settings
     */
    public Map<String, String> getSettings() {
        return settings;
    }

    /**
     * Returns whether underscore-to-camel-case mapping is enabled.
     * @return the mapUnderscoreToCamelCase
     */
    public boolean isMapUnderscoreToCamelCase() {
        return mapUnderscoreToCamelCase;
    }

    /**
     * Sets whether underscore-to-camel-case mapping is enabled.
     * @param mapUnderscoreToCamelCase the flag
     */
    public void setMapUnderscoreToCamelCase(boolean mapUnderscoreToCamelCase) {
        this.mapUnderscoreToCamelCase = mapUnderscoreToCamelCase;
    }

    /**
     * Returns whether MyBatis integration is enabled.
     * @return the enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether MyBatis integration is enabled.
     * @param enabled the flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "MyBatisConfig{mapperPackages=" + mapperPackages
                + ", mapperLocations=" + mapperLocations
                + ", typeAliasesPackages=" + typeAliasesPackages
                + ", mapUnderscoreToCamelCase=" + mapUnderscoreToCamelCase + "}";
    }
}
