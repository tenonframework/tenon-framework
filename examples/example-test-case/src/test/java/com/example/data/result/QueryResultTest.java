package com.example.data.result;

import org.junit.jupiter.api.Test;
import org.tenonframework.data.page.Page;
import org.tenonframework.data.page.PageRequest;
import org.tenonframework.data.page.Sort;
import org.tenonframework.data.result.QueryResult;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the query result carrier, its copies, mapping and page conversion.
 *
 * @author Tang
 */
class QueryResultTest {

    @Test
    void basicFieldsAndDefensiveCopies() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", "db1");
        QueryResult<String> result = QueryResult.of(Arrays.asList("a", "b"),
                PageRequest.of(2, 10, Sort.by("name")), 42, 12L, metadata);
        assertEquals(Arrays.asList("a", "b"), result.getRows());
        assertEquals(42L, result.getTotal());
        assertEquals(2, result.getPage());
        assertEquals(10, result.getSize());
        assertEquals(Sort.by("name"), result.getSort());
        assertEquals(12L, result.getElapsedMillis());
        assertEquals("db1", result.getMetadata().get("source"));
        metadata.put("source", "changed");
        assertEquals("db1", result.getMetadata().get("source"));
        assertThrows(UnsupportedOperationException.class,
                () -> result.getMetadata().put("x", 1));
        assertThrows(UnsupportedOperationException.class, () -> result.getRows().add("c"));
    }

    @Test
    void defaultsAndEmpty() {
        QueryResult<String> result = QueryResult.of(null, PageRequest.of(1, 5), -3, -9, null);
        assertEquals(Collections.emptyList(), result.getRows());
        assertEquals(QueryResult.UNKNOWN_TOTAL, result.getTotal());
        assertEquals(0L, result.getElapsedMillis());
        assertTrue(result.getMetadata().isEmpty());
        QueryResult<String> empty = QueryResult.empty(PageRequest.of(1, 5));
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRows().isEmpty());
        assertFalse(empty.toString().isEmpty());
    }

    @Test
    void withMethodsReturnNewInstances() {
        QueryResult<String> base = QueryResult.of(Collections.singletonList("a"),
                PageRequest.of(1, 5), 1);
        QueryResult<String> withMeta = base.withMetadata("trace", "t1");
        assertEquals("t1", withMeta.getMetadata().get("trace"));
        assertTrue(base.getMetadata().isEmpty());
        QueryResult<String> withElapsed = withMeta.withElapsedMillis(7);
        assertEquals(7L, withElapsed.getElapsedMillis());
        assertEquals(0L, base.getElapsedMillis());
        assertEquals("t1", withElapsed.getMetadata().get("trace"));
        assertThrows(IllegalArgumentException.class, () -> base.withMetadata(" ", 1));
    }

    @Test
    void asPageConvertsWithoutDuplicatingRows() {
        QueryResult<Integer> result = QueryResult.of(Arrays.asList(1, 2),
                PageRequest.of(1, 2), 5);
        Page<Integer> page = result.asPage();
        assertEquals(result.getRows(), page.getContent());
        assertEquals(5L, page.getTotal());
        assertEquals(3, page.getTotalPages());
        QueryResult<Integer> unknown = QueryResult.of(Arrays.asList(1),
                PageRequest.of(1, 2), QueryResult.UNKNOWN_TOTAL);
        assertThrows(IllegalStateException.class, unknown::asPage);
    }

    @Test
    void mapPreservesEverythingElse() {
        QueryResult<Integer> result = QueryResult.of(Arrays.asList(1, 2),
                PageRequest.of(1, 2), 8, 3L, Collections.singletonMap("k", "v"));
        QueryResult<String> mapped = result.map(String::valueOf);
        assertEquals(Arrays.asList("1", "2"), mapped.getRows());
        assertEquals(8L, mapped.getTotal());
        assertEquals(3L, mapped.getElapsedMillis());
        assertEquals("v", mapped.getMetadata().get("k"));
        assertThrows(IllegalArgumentException.class, () -> result.map(null));
    }
}
