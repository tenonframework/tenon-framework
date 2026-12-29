package org.tenonframework.plugin;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * Host-visible JDBC driver wrapper that delegates to a plugin-provided driver.
 *
 * <p>{@code DriverManager} rejects deregistration when the caller class loader cannot load the
 * driver class, which is always the case for drivers loaded by an isolated plugin class loader.
 * Registering this host-loaded wrapper keeps the delegate reachable through
 * {@code DriverManager} while allowing the plugin framework to deregister it at unload.</p>
 *
 * @author Tang
 */
final class TrackedDriver implements Driver {

    private final Driver delegate;
    private final String delegateClassName;

    TrackedDriver(Driver delegate) {
        this.delegate = delegate;
        this.delegateClassName = delegate.getClass().getName();
    }

    String delegateClassName() {
        return delegateClassName;
    }

    @Override
    public Connection connect(String url, Properties info) throws SQLException {
        return delegate.connect(url, info);
    }

    @Override
    public boolean acceptsURL(String url) throws SQLException {
        return delegate.acceptsURL(url);
    }

    @Override
    public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) throws SQLException {
        return delegate.getPropertyInfo(url, info);
    }

    @Override
    public int getMajorVersion() {
        return delegate.getMajorVersion();
    }

    @Override
    public int getMinorVersion() {
        return delegate.getMinorVersion();
    }

    @Override
    public boolean jdbcCompliant() {
        return delegate.jdbcCompliant();
    }

    @Override
    public Logger getParentLogger() {
        try {
            return delegate.getParentLogger();
        } catch (java.sql.SQLFeatureNotSupportedException e) {
            return Logger.getLogger("org.tenonframework.plugin");
        }
    }
}
