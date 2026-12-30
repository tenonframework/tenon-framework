package org.tenonframework.data.mybatis.tx;

import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.tenonframework.aop.tx.AbstractTransactionManager;
import org.tenonframework.aop.tx.Isolation;
import org.tenonframework.aop.tx.TransactionDefinition;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.data.mybatis.session.SqlSessionContext;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Transaction manager backed by MyBatis {@link SqlSession} instances for every configured
 * datasource.
 *
 * <p>Delegates physical transaction control to the JDBC connection owned by each session
 * opened with {@code autoCommit=false}. Sessions are bound to {@link SqlSessionContext} by
 * datasource name so mapper proxies join the same transaction. Each datasource is committed
 * or rolled back independently; this is not a distributed XA transaction.</p>
 *
 * @author Tang
 */
public final class MyBatisTransactionManager extends AbstractTransactionManager {

    private static final Log LOG = LogFactory.getLog(MyBatisTransactionManager.class);

    private final Map<String, SqlSessionFactory> sqlSessionFactories;

    /**
     * Creates a new transaction manager.
     * @param sqlSessionFactories the factories keyed by datasource name
     */
    public MyBatisTransactionManager(Map<String, SqlSessionFactory> sqlSessionFactories) {
        this.sqlSessionFactories = new LinkedHashMap<>(sqlSessionFactories);
    }

    /**
     * Begins a physical transaction by opening one non-auto-commit session per datasource.
     * @param definition the definition
     */
    @Override
    protected void doBegin(TransactionDefinition definition) {
        List<String> opened = new ArrayList<>();
        try {
            for (Map.Entry<String, SqlSessionFactory> entry : sqlSessionFactories.entrySet()) {
                String name = entry.getKey();
                SqlSession session = entry.getValue().openSession(false);
                try {
                    applyIsolation(name, session, definition.getIsolation());
                    applyReadOnly(name, session, definition.isReadOnly());
                    SqlSessionContext.bind(name, session);
                    opened.add(name);
                } catch (RuntimeException e) {
                    closeQuietly(name, session);
                    throw e;
                }
            }
        } catch (RuntimeException e) {
            for (String name : opened) {
                SqlSession session = SqlSessionContext.current(name);
                if (session != null) {
                    closeQuietly(name, session);
                    SqlSessionContext.clear(name);
                }
            }
            throw e;
        }
    }

    /**
     * Detaches active sessions for {@code NOT_SUPPORTED} so that mapper calls inside the
     * non-transactional scope do not silently join the suspended outer transaction.
     * @return the detached sessions keyed by datasource name
     */
    @Override
    protected Object doSuspend() {
        Map<String, SqlSession> suspended = new LinkedHashMap<>();
        for (String name : sqlSessionFactories.keySet()) {
            SqlSession session = SqlSessionContext.current(name);
            if (session != null) {
                suspended.put(name, session);
                SqlSessionContext.clear(name);
            }
        }
        return suspended;
    }

    /**
     * Reattaches sessions detached by {@link #doSuspend()}.
     * @param suspended the detached sessions
     */
    @Override
    @SuppressWarnings("unchecked")
    protected void doResume(Object suspended) {
        if (!(suspended instanceof Map<?, ?>)) {
            return;
        }
        for (Map.Entry<String, SqlSession> entry
                : ((Map<String, SqlSession>) suspended).entrySet()) {
            SqlSessionContext.bind(entry.getKey(), entry.getValue());
        }
    }

    /**
     * Commits and closes the active session of each datasource.
     */
    @Override
    protected void doCommit() {
        RuntimeException failure = null;
        for (String name : sqlSessionFactories.keySet()) {
            SqlSession session = SqlSessionContext.current(name);
            if (session == null) {
                continue;
            }
            try {
                session.commit();
            } catch (RuntimeException e) {
                failure = append(failure, e);
            } finally {
                failure = closeAndClear(name, session, failure);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    /**
     * Rolls back and closes the active session of each datasource.
     */
    @Override
    protected void doRollback() {
        RuntimeException failure = null;
        for (String name : sqlSessionFactories.keySet()) {
            SqlSession session = SqlSessionContext.current(name);
            if (session == null) {
                continue;
            }
            try {
                session.rollback();
            } catch (RuntimeException e) {
                LOG.warn("Rollback failed for datasource '" + name + "'", e);
            } finally {
                failure = closeAndClear(name, session, failure);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    /**
     * Applies the requested isolation level to one session connection.
     */
    private void applyIsolation(String datasourceName, SqlSession session, Isolation isolation) {
        if (isolation == null || isolation == Isolation.DEFAULT) {
            return;
        }
        int level = toJdbcIsolation(isolation);
        try {
            session.getConnection().setTransactionIsolation(level);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to set transaction isolation '" + isolation
                    + "' for datasource '" + datasourceName + "'", e);
        }
    }

    /**
     * Applies the read-only hint to one session connection when supported.
     */
    private void applyReadOnly(String datasourceName, SqlSession session, boolean readOnly) {
        if (!readOnly) {
            return;
        }
        try {
            session.getConnection().setReadOnly(true);
        } catch (SQLException e) {
            // Some drivers do not support read-only; treat it as a hint, not a failure.
            LOG.debug("Read-only hint ignored for datasource '" + datasourceName
                    + "': " + e.getMessage());
        }
    }

    private RuntimeException closeAndClear(String name, SqlSession session, RuntimeException failure) {
        try {
            session.close();
        } catch (RuntimeException e) {
            failure = append(failure, e);
        } finally {
            SqlSessionContext.clear(name);
        }
        return failure;
    }

    private void closeQuietly(String name, SqlSession session) {
        try {
            session.close();
        } catch (RuntimeException e) {
            LOG.warn("Failed to close session for datasource '" + name + "'", e);
        }
    }

    private RuntimeException append(RuntimeException first, RuntimeException next) {
        if (first == null) {
            return next;
        }
        if (first != next) {
            first.addSuppressed(next);
        }
        return first;
    }

    /**
     * Maps a Tenon isolation level to the JDBC constant.
     */
    private static int toJdbcIsolation(Isolation isolation) {
        switch (isolation) {
            case READ_UNCOMMITTED:
                return Connection.TRANSACTION_READ_UNCOMMITTED;
            case READ_COMMITTED:
                return Connection.TRANSACTION_READ_COMMITTED;
            case REPEATABLE_READ:
                return Connection.TRANSACTION_REPEATABLE_READ;
            case SERIALIZABLE:
                return Connection.TRANSACTION_SERIALIZABLE;
            default:
                return Connection.TRANSACTION_READ_COMMITTED;
        }
    }
}
