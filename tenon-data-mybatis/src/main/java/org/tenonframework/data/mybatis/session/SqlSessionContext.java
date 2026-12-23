package org.tenonframework.data.mybatis.session;

import org.apache.ibatis.session.SqlSession;
import org.tenonframework.core.thread.ThreadValue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Holds {@link SqlSession} instances bound to the current scope or thread, keyed by datasource name.
 *
 * <p>Mapper proxies consult this holder so that calls made inside a {@code @Transactional}
 * scope share one session and one JDBC connection per datasource, while calls outside any
 * transaction use a short-lived auto-commit session. A stack is kept per datasource so that
 * {@code REQUIRES_NEW} can suspend outer sessions and restore them after the inner transaction
 * completes.</p>
 *
 * @author Tang
 */
public final class SqlSessionContext {

    private static final ThreadValue<Map<String, Deque<SqlSession>>> STACKS =
            ThreadValue.withInitial(LinkedHashMap::new);

    private SqlSessionContext() {
    }

    /**
     * Binds a new transactional session for one datasource, suspending the current session
     * for that datasource beneath it.
     * @param datasourceName the datasource name
     * @param session the session
     */
    public static void bind(String datasourceName, SqlSession session) {
        stacks().computeIfAbsent(key(datasourceName), ignored -> new ArrayDeque<>()).push(session);
    }

    /**
     * Returns the active session for one datasource, or {@code null} when none is bound.
     * @param datasourceName the datasource name
     * @return the session or {@code null}
     */
    public static SqlSession current(String datasourceName) {
        Deque<SqlSession> stack = stacks().get(key(datasourceName));
        return stack == null ? null : stack.peek();
    }

    /**
     * Ends the active session for one datasource and resumes the one suspended beneath it.
     * @param datasourceName the datasource name
     */
    public static void clear(String datasourceName) {
        Map<String, Deque<SqlSession>> stacks = stacks();
        String key = key(datasourceName);
        Deque<SqlSession> stack = stacks.get(key);
        if (stack == null) {
            return;
        }
        stack.poll();
        if (stack.isEmpty()) {
            stacks.remove(key);
        }
        if (stacks.isEmpty()) {
            STACKS.remove();
        }
    }

    /**
     * Removes all session stacks from the current scope or thread.
     */
    public static void clearAll() {
        STACKS.remove();
    }

    private static Map<String, Deque<SqlSession>> stacks() {
        return STACKS.get();
    }

    private static String key(String datasourceName) {
        return datasourceName == null ? "" : datasourceName;
    }
}
