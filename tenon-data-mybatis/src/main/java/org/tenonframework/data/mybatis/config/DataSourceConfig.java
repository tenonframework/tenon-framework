package org.tenonframework.data.mybatis.config;

/**
 * Configuration of one named datasource entry under the root-level {@code datasource} section
 * of {@code config.yml}. Values mirror commonly used HikariCP settings while remaining
 * independent of any concrete pool implementation.
 *
 * @author Tang
 */
public final class DataSourceConfig {

    private String name = "primary";
    private boolean main;
    private String driver;
    private String url;
    private String username;
    private String password = "";
    private int maximumPoolSize = 10;
    private int minimumIdle = 2;
    private long connectionTimeout = 30000L;
    private long idleTimeout = 600000L;
    private long maxLifetime = 1800000L;
    private String poolName = "tenon-pool";
    private final MyBatisConfig myBatis = new MyBatisConfig();

    /**
     * Returns the datasource name used as the registry key.
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the datasource name.
     * @param name the name
     */
    public void setName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name.trim();
        }
    }

    /**
     * Returns whether this datasource is the primary one.
     * @return {@code true} when marked as main
     */
    public boolean isMain() {
        return main;
    }

    /**
     * Marks this datasource as the primary one.
     * @param main the flag
     */
    public void setMain(boolean main) {
        this.main = main;
    }

    /**
     * Returns the JDBC driver class name.
     * @return the driver
     */
    public String getDriver() {
        return driver;
    }

    /**
     * Sets the JDBC driver class name.
     * @param driver the driver
     */
    public void setDriver(String driver) {
        this.driver = driver;
    }

    /**
     * Returns the JDBC URL.
     * @return the url
     */
    public String getUrl() {
        return url;
    }

    /**
     * Sets the JDBC URL.
     * @param url the url
     */
    public void setUrl(String url) {
        this.url = url;
    }

    /**
     * Returns the database user.
     * @return the username
     */
    public String getUsername() {
        return username;
    }

    /**
     * Sets the database user.
     * @param username the username
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /**
     * Returns the database password.
     * @return the password
     */
    public String getPassword() {
        return password;
    }

    /**
     * Sets the database password.
     * @param password the password
     */
    public void setPassword(String password) {
        this.password = password == null ? "" : password;
    }

    /**
     * Returns the maximum pool size.
     * @return the maximumPoolSize
     */
    public int getMaximumPoolSize() {
        return maximumPoolSize;
    }

    /**
     * Sets the maximum pool size.
     * @param maximumPoolSize the maximumPoolSize
     */
    public void setMaximumPoolSize(int maximumPoolSize) {
        if (maximumPoolSize > 0) {
            this.maximumPoolSize = maximumPoolSize;
        }
    }

    /**
     * Returns the minimum idle connections.
     * @return the minimumIdle
     */
    public int getMinimumIdle() {
        return minimumIdle;
    }

    /**
     * Sets the minimum idle connections.
     * @param minimumIdle the minimumIdle
     */
    public void setMinimumIdle(int minimumIdle) {
        if (minimumIdle >= 0) {
            this.minimumIdle = minimumIdle;
        }
    }

    /**
     * Returns the connection timeout in milliseconds.
     * @return the connectionTimeout
     */
    public long getConnectionTimeout() {
        return connectionTimeout;
    }

    /**
     * Sets the connection timeout in milliseconds.
     * @param connectionTimeout the connectionTimeout
     */
    public void setConnectionTimeout(long connectionTimeout) {
        if (connectionTimeout > 0) {
            this.connectionTimeout = connectionTimeout;
        }
    }

    /**
     * Returns the idle timeout in milliseconds.
     * @return the idleTimeout
     */
    public long getIdleTimeout() {
        return idleTimeout;
    }

    /**
     * Sets the idle timeout in milliseconds.
     * @param idleTimeout the idleTimeout
     */
    public void setIdleTimeout(long idleTimeout) {
        if (idleTimeout > 0) {
            this.idleTimeout = idleTimeout;
        }
    }

    /**
     * Returns the maximum connection lifetime in milliseconds.
     * @return the maxLifetime
     */
    public long getMaxLifetime() {
        return maxLifetime;
    }

    /**
     * Sets the maximum connection lifetime in milliseconds.
     * @param maxLifetime the maxLifetime
     */
    public void setMaxLifetime(long maxLifetime) {
        if (maxLifetime > 0) {
            this.maxLifetime = maxLifetime;
        }
    }

    /**
     * Returns the pool name.
     * @return the poolName
     */
    public String getPoolName() {
        return poolName;
    }

    /**
     * Sets the pool name.
     * @param poolName the poolName
     */
    public void setPoolName(String poolName) {
        if (poolName != null && !poolName.trim().isEmpty()) {
            this.poolName = poolName.trim();
        }
    }

    /**
     * Returns the MyBatis configuration nested under this datasource.
     * @return the myBatis configuration, never {@code null}
     */
    public MyBatisConfig getMyBatis() {
        return myBatis;
    }

    /**
     * Returns whether the configuration has a JDBC URL.
     * @return {@code true} when a url is set
     */
    public boolean isConfigured() {
        return url != null && !url.trim().isEmpty();
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "DataSourceConfig{name='" + name + "', main=" + main + ", url='" + url
                + "', driver='" + driver + "', username='" + username
                + "', maximumPoolSize=" + maximumPoolSize
                + ", minimumIdle=" + minimumIdle + ", myBatis=" + myBatis + "}";
    }
}
