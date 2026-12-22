package com.example.data;

import com.example.data.mapper.UserMapper;
import com.google.inject.Inject;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.tenonframework.data.mybatis.session.SqlSessionFactoryRegistry;
import org.tenonframework.test.junit.TenonExtension;
import org.tenonframework.test.mark.TenonTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that SQL statements are loaded from the XML mappers declared in
 * {@code mapper-locations}, and that each datasource only owns its own statements. db2 mixes
 * styles in one interface: only {@code findByUser} comes from XML; see
 * {@link AnnotationMapperTest} for the annotation statements.
 *
 * @author Tang
 */
@TenonTest(basePackages = "com.example.data", properties = "app.name=xml-mapper-test")
@ExtendWith(TenonExtension.class)
class XmlMapperTest {

    @Inject
    private SqlSessionFactoryRegistry factories;

    @Test
    void eachXmlDatasourceLoadsOnlyItsOwnStatements() {
        assertStatements("db1", "com.example.data.mapper.UserMapper",
                "mapper/db1/UserMapper.xml",
                "insert", "findById", "findAll", "deleteById");
        assertStatements("db2", "com.example.data.mapper2.OrderMapper",
                "mapper/db2/OrderMapper.xml",
                "findByUser");
        assertStatements("db3", "com.example.data.mapper3.ProductMapper",
                "mapper/db3/ProductMapper.xml",
                "insert", "findById", "findAll", "findByCategory", "deleteById");

        Configuration db1 = factories.get("db1").getConfiguration();
        assertFalse(db1.hasStatement("com.example.data.mapper2.OrderMapper.findAll"));
        assertFalse(db1.hasStatement("com.example.data.mapper3.ProductMapper.findAll"));
        assertFalse(db1.hasStatement("com.example.data.mapper2.OrderMapper.insert"));

        // The remaining OrderMapper methods are annotation statements, not XML.
        String annotationId = "com.example.data.mapper2.OrderMapper.findAll";
        assertTrue(factories.get("db2").getConfiguration().getMappedStatement(annotationId)
                .getResource().endsWith(".java (best guess)"));
    }

    @Test
    void xmlSqlCanBeExecuted() {
        SqlSessionFactory factory = factories.get("db1");
        String sql = factory.getConfiguration()
                .getMappedStatement("com.example.data.mapper.UserMapper.findAll")
                .getBoundSql(null).getSql();
        assertTrue(sql.contains("id, name"));
        assertTrue(sql.contains("FROM users"));
        try (SqlSession session = factory.openSession(true)) {
            assertNotNull(session.getMapper(UserMapper.class).findAll());
        }
    }

    private void assertStatements(String datasource, String namespace, String xmlResource,
                                  String... methods) {
        SqlSessionFactory factory = factories.get(datasource);
        assertNotNull(factory, "missing factory " + datasource);
        Configuration configuration = factory.getConfiguration();
        assertTrue(configuration.isResourceLoaded(xmlResource),
                datasource + " did not load " + xmlResource);
        for (String method : methods) {
            String id = namespace + "." + method;
            assertTrue(configuration.hasStatement(id), datasource + " is missing " + id);
            assertEquals(xmlResource, configuration.getMappedStatement(id).getResource(),
                    id + " should come from the XML mapper");
        }
    }
}
