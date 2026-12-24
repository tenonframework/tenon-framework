package com.example.data.mybatis;

import org.junit.jupiter.api.Test;
import org.tenonframework.data.mybatis.page.OrderBy;
import org.tenonframework.data.page.Direction;
import org.tenonframework.data.page.Sort;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies whitelist based ORDER BY generation and fail-fast rejection.
 *
 * @author Tang
 */
class OrderByTest {

    private static final Map<String, String> COLUMNS = new HashMap<>();

    static {
        COLUMNS.put("name", "name");
        COLUMNS.put("createTime", "create_time");
        COLUMNS.put("id", "id");
    }

    @Test
    void buildsFragmentFromWhitelistedColumns() {
        assertEquals("ORDER BY name ASC, create_time DESC",
                OrderBy.of(Sort.parse("name:asc,createTime:desc"), COLUMNS));
        assertEquals("ORDER BY id DESC", OrderBy.of(Sort.by("id", Direction.DESC), COLUMNS));
    }

    @Test
    void unsortedProducesEmptyString() {
        assertEquals("", OrderBy.of(null, COLUMNS));
        assertEquals("", OrderBy.of(Sort.unsorted(), COLUMNS));
        assertEquals("", OrderBy.of(Sort.parse(" "), COLUMNS));
    }

    @Test
    void unknownPropertyFailsFast() {
        assertThrows(IllegalArgumentException.class,
                () -> OrderBy.of(Sort.by("unknown"), COLUMNS));
        assertThrows(IllegalArgumentException.class,
                () -> OrderBy.of(Sort.by("id; DROP TABLE users"), COLUMNS));
        assertThrows(IllegalArgumentException.class, () -> OrderBy.of(Sort.by("id"), null));
    }

    @Test
    void illegalColumnInWhitelistIsRejected() {
        Map<String, String> dangerous = Collections.singletonMap("id", "id; DROP TABLE users");
        assertThrows(IllegalArgumentException.class,
                () -> OrderBy.of(Sort.by("id"), dangerous));
        Map<String, String> qualified = Collections.singletonMap("id", "users.id");
        assertThrows(IllegalArgumentException.class,
                () -> OrderBy.of(Sort.by("id"), qualified));
    }

    @Test
    void tieBreakerIsAppendedOnlyWhenMissing() {
        assertEquals("ORDER BY name ASC, id ASC",
                OrderBy.of(Sort.by("name"), COLUMNS, "id"));
        assertEquals("ORDER BY id DESC",
                OrderBy.of(Sort.by("id", Direction.DESC), COLUMNS, "id"));
        assertEquals("ORDER BY id ASC",
                OrderBy.of(Sort.unsorted(), COLUMNS, "id"));
        assertEquals("ORDER BY name ASC",
                OrderBy.of(Sort.by("name"), COLUMNS, null));
        assertThrows(IllegalArgumentException.class,
                () -> OrderBy.of(Sort.by("name"), COLUMNS, "notAllowed"));
    }
}
