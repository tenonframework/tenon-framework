package org.tenonframework.data.mybatis.page;

import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.tenonframework.core.tool.Assert;
import org.tenonframework.data.mybatis.session.SqlSessionContext;
import org.tenonframework.data.page.Page;
import org.tenonframework.data.page.PageRequest;

import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.ToLongFunction;

/**
 * Runs a count query followed by a row query inside the same MyBatis session and assembles
 * a {@link Page}. The helper mirrors {@code MapperProxy}: it joins the active transactional
 * session when one exists, otherwise opens a short-lived auto-commit session.
 *
 * <p>No MyBatis interceptor is installed and no SQL is rewritten. The mapper owns the
 * {@code LIMIT} clause, typically {@code limit #{offset}, #{size}}; sorting is supplied by
 * the caller through {@link OrderBy}.</p>
 *
 * @author Tang
 */
public final class PageQuery {

    private PageQuery() {
    }

    /**
     * Executes a paged query joining the active transaction of the given datasource.
     *
     * @param datasourceName the datasource name used to look up the active session
     * @param factory the session factory used when no transaction is active
     * @param mapperType the mapper interface
     * @param request the page request
     * @param countQuery the count operation
     * @param rowQuery the row operation, receiving the mapper and the page request
     * @param <M> the mapper type
     * @param <T> the row type
     * @return the assembled page
     */
    public static <M, T> Page<T> query(String datasourceName, SqlSessionFactory factory,
                                       Class<M> mapperType, PageRequest request,
                                       ToLongFunction<M> countQuery,
                                       BiFunction<M, PageRequest, List<T>> rowQuery) {
        Assert.notNull(factory, "SqlSessionFactory must not be null");
        Assert.notNull(mapperType, "Mapper type must not be null");
        Assert.notNull(request, "Page request must not be null");
        Assert.notNull(countQuery, "Count query must not be null");
        Assert.notNull(rowQuery, "Row query must not be null");
        SqlSession active = datasourceName == null
                ? null
                : SqlSessionContext.current(datasourceName);
        if (active != null) {
            return execute(active, mapperType, request, countQuery, rowQuery);
        }
        try (SqlSession session = factory.openSession(true)) {
            return execute(session, mapperType, request, countQuery, rowQuery);
        }
    }

    /**
     * Executes a paged query without joining any transactional session.
     *
     * @param factory the session factory
     * @param mapperType the mapper interface
     * @param request the page request
     * @param countQuery the count operation
     * @param rowQuery the row operation
     * @param <M> the mapper type
     * @param <T> the row type
     * @return the assembled page
     */
    public static <M, T> Page<T> query(SqlSessionFactory factory, Class<M> mapperType,
                                       PageRequest request, ToLongFunction<M> countQuery,
                                       BiFunction<M, PageRequest, List<T>> rowQuery) {
        return query(null, factory, mapperType, request, countQuery, rowQuery);
    }

    private static <M, T> Page<T> execute(SqlSession session, Class<M> mapperType,
                                          PageRequest request, ToLongFunction<M> countQuery,
                                          BiFunction<M, PageRequest, List<T>> rowQuery) {
        M mapper = session.getMapper(mapperType);
        long total = countQuery.applyAsLong(mapper);
        if (total <= 0) {
            return Page.empty(request);
        }
        if (request.offset() >= total) {
            return Page.of(Collections.emptyList(), request, total);
        }
        List<T> rows = rowQuery.apply(mapper, request);
        return Page.of(rows, request, total);
    }
}
