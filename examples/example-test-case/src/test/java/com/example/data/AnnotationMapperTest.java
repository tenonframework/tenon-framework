package com.example.data;

import com.example.data.mapper2.OrderMapper;
import com.example.data.model.Order;
import com.google.inject.Inject;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.tenonframework.data.mybatis.session.SqlSessionFactoryRegistry;
import org.tenonframework.test.junit.TenonExtension;
import org.tenonframework.test.mark.TenonTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that annotation SQL and XML SQL coexist in the same {@code OrderMapper} interface:
 * four methods keep {@code @Select}/{@code @Insert}/{@code @Delete}, while {@code findByUser}
 * is declared in {@code mapper/db2/OrderMapper.xml}.
 *
 * @author Tang
 */
@TenonTest(basePackages = "com.example.data", properties = "app.name=annotation-mapper-test")
@ExtendWith(TenonExtension.class)
class AnnotationMapperTest {

    private static final String NAMESPACE = "com.example.data.mapper2.OrderMapper";

    @Inject
    private SqlSessionFactoryRegistry factories;

    @Test
    void annotationStatementsAreRegisteredForDb2() {
        Configuration configuration = factories.get("db2").getConfiguration();
        assertTrue(configuration.getMapperRegistry().hasMapper(OrderMapper.class));
        for (String method : new String[]{"insert", "findById", "findAll", "deleteById"}) {
            String id = NAMESPACE + "." + method;
            assertTrue(configuration.hasStatement(id), "db2 is missing " + id);
            assertTrue(configuration.getMappedStatement(id).getResource().endsWith(".java (best guess)"),
                    id + " should come from annotations, got "
                            + configuration.getMappedStatement(id).getResource());
        }

        MappedStatement findByUser = configuration.getMappedStatement(NAMESPACE + ".findByUser");
        assertEquals("mapper/db2/OrderMapper.xml", findByUser.getResource(),
                "findByUser should come from the XML mapper");
        assertTrue(configuration.isResourceLoaded("mapper/db2/OrderMapper.xml"));
    }

    @Test
    void annotationSqlCanBeExecuted() {
        SqlSessionFactory factory = factories.get("db2");
        String sql = factory.getConfiguration().getMappedStatement(NAMESPACE + ".findAll")
                .getBoundSql(null).getSql();
        assertTrue(sql.contains("id, user_id, amount, status"));
        assertTrue(sql.contains("FROM orders"));
        try (SqlSession session = factory.openSession(true)) {
            assertNotNull(session.getMapper(OrderMapper.class).findAll());
        }
    }

    @Test
    void annotationInsertAndXmlQueryWorkTogether() {
        SqlSessionFactory factory = factories.get("db2");
        long id = 9001L;
        long userId = 9002L;
        OrderMapper mapper;
        try (SqlSession session = factory.openSession(true)) {
            mapper = session.getMapper(OrderMapper.class);
            assertEquals(1, mapper.insert(new Order(id, userId, new BigDecimal("12.50"), "PAID")));
            List<Order> orders = mapper.findByUser(userId);
            assertEquals(1, orders.size());
            assertEquals(id, orders.get(0).getId());
            assertEquals(userId, orders.get(0).getUserId());
            assertEquals(new BigDecimal("12.50"), orders.get(0).getAmount());
        } finally {
            try (SqlSession session = factory.openSession(true)) {
                session.getMapper(OrderMapper.class).deleteById(id);
            }
        }
    }

    @Test
    void annotationStatementsAreIsolatedFromOtherDatasources() {
        assertFalse(factories.get("db1").getConfiguration().hasStatement(NAMESPACE + ".findAll"));
        assertFalse(factories.get("db3").getConfiguration().hasStatement(NAMESPACE + ".findAll"));
        assertFalse(factories.get("db1").getConfiguration().hasStatement(NAMESPACE + ".findByUser"));
    }
}
