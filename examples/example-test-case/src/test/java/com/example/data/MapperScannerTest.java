package com.example.data;

import com.example.data.mapper.UserMapper;
import com.example.data.mapper2.OrderMapper;
import com.example.data.mapper3.ProductMapper;
import org.junit.jupiter.api.Test;
import org.tenonframework.data.mybatis.mapper.MapperScanner;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies mapper interface discovery, which feeds both MyBatisModule bindings and
 * MyBatis Configuration registration.
 *
 * @author Tang
 */
class MapperScannerTest {

    @Test
    void discoversAllMapperInterfaces() {
        Set<Class<?>> mappers = new MapperScanner().scan(
                "com.example.data.mapper", "com.example.data.mapper2", "com.example.data.mapper3");
        assertEquals(3, mappers.size());
        assertTrue(mappers.contains(UserMapper.class));
        assertTrue(mappers.contains(OrderMapper.class));
        assertTrue(mappers.contains(ProductMapper.class));
        assertTrue(mappers.stream().allMatch(Class::isInterface));
    }

    @Test
    void ignoresBlankPackages() {
        assertTrue(new MapperScanner().scan("", null, "  ").isEmpty());
    }
}
