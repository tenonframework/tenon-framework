package org.tenonframework.data.mybatis.mapper;

import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.tenonframework.data.mybatis.session.SqlSessionContext;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Invocation handler for a mapper bean bound to one datasource. Resolves a real MyBatis mapper
 * from that datasource's transactional session when present, otherwise opens a short-lived
 * auto-commit session for the call.
 *
 * @param <T> the mapper interface type
 * @author Tang
 */
public final class MapperProxy<T> implements InvocationHandler {

    private final String datasourceName;
    private final SqlSessionFactory sqlSessionFactory;
    private final Class<T> mapperInterface;

    /**
     * Creates a new mapper proxy handler.
     * @param datasourceName the datasource name
     * @param sqlSessionFactory the sqlSessionFactory
     * @param mapperInterface the mapperInterface
     */
    public MapperProxy(String datasourceName, SqlSessionFactory sqlSessionFactory,
                       Class<T> mapperInterface) {
        this.datasourceName = datasourceName;
        this.sqlSessionFactory = sqlSessionFactory;
        this.mapperInterface = mapperInterface;
    }

    /**
     * Invokes the mapper method, joining the active transaction when available.
     * @param proxy the proxy
     * @param method the method
     * @param args the args
     * @return the result
     * @throws Throwable if the operation fails
     */
    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        SqlSession active = SqlSessionContext.current(datasourceName);
        if (active != null) {
            return invokeOn(method, args, active);
        }
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            return invokeOn(method, args, session);
        }
    }

    /**
     * Invokes the method on a mapper obtained from the given session, unwrapping reflection errors.
     */
    private Object invokeOn(Method method, Object[] args, SqlSession session) throws Throwable {
        try {
            return method.invoke(session.getMapper(mapperInterface), args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
