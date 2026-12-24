package com.example.data.mybatis;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.data.mybatis.page.OrderBy;
import org.tenonframework.data.mybatis.page.PageQuery;
import org.tenonframework.data.mybatis.session.SqlSessionContext;
import org.tenonframework.data.page.Direction;
import org.tenonframework.data.page.Page;
import org.tenonframework.data.page.PageRequest;
import org.tenonframework.data.page.Sort;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the paging helper against an in-memory H2 database built with the plain
 * MyBatis API, so the test does not depend on framework configuration.
 *
 * @author Tang
 */
class PageQueryTest {

    private static final Map<String, String> COLUMNS = Map.of("id", "id", "name", "name");
    private static SqlSessionFactory FACTORY;

    /** Mapper used only by this test. Column names come from OrderBy, never from the request. */
    public interface ItemMapper {

        /** @return the total row count */
        @Select("SELECT COUNT(*) FROM items")
        long countAll();

        /** @param req the page request
         *  @param orderBy the whitelisted ORDER BY fragment
         *  @return the rows */
        @Select("SELECT id, name FROM items ${orderBy} LIMIT #{req.size} OFFSET #{req.offset}")
        List<Map<String, Object>> selectPage(@Param("req") PageRequest req,
                                             @Param("orderBy") String orderBy);
    }

    @BeforeAll
    static void setup() throws Exception {
        UnpooledDataSource dataSource = new UnpooledDataSource("org.h2.Driver",
                "jdbc:h2:mem:pagequery;DB_CLOSE_DELAY=-1", "sa", "");
        Environment environment = new Environment("test", new JdbcTransactionFactory(), dataSource);
        Configuration configuration = new Configuration(environment);
        configuration.addMapper(ItemMapper.class);
        FACTORY = new SqlSessionFactoryBuilder().build(configuration);
        try (SqlSession session = FACTORY.openSession(true)) {
            Connection connection = session.getConnection();
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE items (id INT PRIMARY KEY, name VARCHAR(50))");
                for (int i = 1; i <= 25; i++) {
                    statement.execute("INSERT INTO items VALUES (" + i + ", 'item-" + i + "')");
                }
            }
        }
    }

    @Test
    void returnsRequestedSliceAndMetadata() {
        Page<Map<String, Object>> page = PageQuery.query(FACTORY, ItemMapper.class,
                PageRequest.of(2, 10), ItemMapper::countAll,
                (mapper, req) -> mapper.selectPage(req, "ORDER BY id ASC"));
        assertEquals(25L, page.getTotal());
        assertEquals(3, page.getTotalPages());
        assertEquals(2, page.getPage());
        assertEquals(10, page.getNumberOfElements());
        assertTrue(page.hasNext());
        assertTrue(page.hasPrevious());
        assertEquals(11, ((Number) page.getContent().get(0).get("ID")).intValue());
        assertEquals(20, ((Number) page.getContent().get(9).get("ID")).intValue());
    }

    @Test
    void zeroCountSkipsRowQuery() {
        AtomicInteger calls = new AtomicInteger();
        Page<Map<String, Object>> page = PageQuery.query(FACTORY, ItemMapper.class,
                PageRequest.of(1, 10), mapper -> 0L, (mapper, req) -> {
                    calls.incrementAndGet();
                    return mapper.selectPage(req, "ORDER BY id ASC");
                });
        assertEquals(0, calls.get());
        assertTrue(page.isEmpty());
        assertEquals(0L, page.getTotal());
    }

    @Test
    void outOfRangePageSkipsRowQuery() {
        AtomicInteger calls = new AtomicInteger();
        Page<Map<String, Object>> page = PageQuery.query(FACTORY, ItemMapper.class,
                PageRequest.of(100, 10), ItemMapper::countAll, (mapper, req) -> {
                    calls.incrementAndGet();
                    return mapper.selectPage(req, "ORDER BY id ASC");
                });
        assertEquals(0, calls.get());
        assertTrue(page.isEmpty());
        assertEquals(25L, page.getTotal());
        assertEquals(3, page.getTotalPages());
    }

    @Test
    void sortIsAppliedThroughWhitelistedFragment() {
        PageRequest request = PageRequest.of(1, 5, Sort.by("id", Direction.DESC));
        Page<Map<String, Object>> page = PageQuery.query(FACTORY, ItemMapper.class,
                request, ItemMapper::countAll,
                (mapper, req) -> mapper.selectPage(req, OrderBy.of(req.getSort(), COLUMNS, "id")));
        assertEquals(5, page.getNumberOfElements());
        assertEquals(25, ((Number) page.getContent().get(0).get("ID")).intValue());
        assertEquals(21, ((Number) page.getContent().get(4).get("ID")).intValue());
    }

    @Test
    void activeTransactionSessionIsReused() {
        try (SqlSession session = FACTORY.openSession(true)) {
            SqlSessionContext.bind("pagequery-test", session);
            try {
                Page<Map<String, Object>> page = PageQuery.query("pagequery-test", FACTORY,
                        ItemMapper.class, PageRequest.of(1, 3), ItemMapper::countAll,
                        (mapper, req) -> mapper.selectPage(req, "ORDER BY id ASC"));
                assertEquals(3, page.getNumberOfElements());
                assertEquals(25L, page.getTotal());
            } finally {
                SqlSessionContext.clear("pagequery-test");
            }
        }
    }

    @Test
    void nullArgumentsAreRejected() {
        PageRequest request = PageRequest.of(1, 5);
        assertThrows(IllegalArgumentException.class,
                () -> PageQuery.query(null, ItemMapper.class, request, ItemMapper::countAll,
                        (mapper, req) -> mapper.selectPage(req, "ORDER BY id ASC")));
        assertThrows(IllegalArgumentException.class,
                () -> PageQuery.query(FACTORY, null, request, ItemMapper::countAll,
                        (mapper, req) -> mapper.selectPage(req, "ORDER BY id ASC")));
        assertThrows(IllegalArgumentException.class,
                () -> PageQuery.query(FACTORY, ItemMapper.class, null, ItemMapper::countAll,
                        (mapper, req) -> mapper.selectPage(req, "ORDER BY id ASC")));
    }
}
