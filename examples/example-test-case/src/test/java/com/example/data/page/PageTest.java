package com.example.data.page;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.tenonframework.data.page.Page;
import org.tenonframework.data.page.PageRequest;
import org.tenonframework.data.page.Sort;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies derived page metadata, mapping and the JSON shape produced by plain getters.
 *
 * @author Tang
 */
class PageTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void derivedMetadata() throws Exception {
        PageRequest request = PageRequest.of(2, 10, Sort.parse("name:desc"));
        Page<String> page = Page.of(Arrays.asList("a", "b", "c"), request, 25);
        assertEquals(2, page.getPage());
        assertEquals(10, page.getSize());
        assertEquals(25L, page.getTotal());
        assertEquals(3, page.getTotalPages());
        assertEquals(10L, page.getOffset());
        assertEquals(3, page.getNumberOfElements());
        assertArrayEquals(new int[]{1, 2, 3}, page.getNavPages());
        assertFalse(page.isFirst());
        assertFalse(page.isLast());
        assertFalse(page.isEmpty());
        assertTrue(page.hasNext());
        assertTrue(page.hasPrevious());
        assertEquals(Sort.parse("name:desc"), page.getSort());
        assertEquals(Arrays.asList("a", "b", "c"), page.getContent());
        assertThrows(UnsupportedOperationException.class, () -> page.getContent().add("d"));
        JsonNode json = MAPPER.readTree(MAPPER.writeValueAsBytes(page));
        assertEquals(25L, json.get("total").asLong());
        assertEquals(3, json.get("totalPages").asInt());
        assertTrue(json.has("first"));
        assertTrue(json.has("navPages"));
        assertFalse(json.has("hasNext"));
        assertFalse(json.has("hasPrevious"));
        assertEquals("DESC", json.get("sort").get("orders").get(0).get("direction").asText());
    }

    @Test
    void firstLastAndEmptyCases() {
        Page<String> empty = Page.empty(PageRequest.of(1, 10));
        assertTrue(empty.isEmpty());
        assertTrue(empty.isFirst());
        assertTrue(empty.isLast());
        assertFalse(empty.hasNext());
        assertFalse(empty.hasPrevious());
        assertEquals(0, empty.getTotalPages());
        assertArrayEquals(new int[0], empty.getNavPages());

        Page<String> last = Page.of(Collections.singletonList("x"), 3, 10, 21);
        assertTrue(last.isLast());
        assertFalse(last.hasNext());
        assertTrue(last.hasPrevious());
        assertFalse(last.isFirst());
    }

    @Test
    void negativeTotalIsClampedAndNullContentIsTreatedAsEmpty() {
        Page<String> page = Page.of(null, 1, 5, -9);
        assertEquals(0L, page.getTotal());
        assertTrue(page.isEmpty());
        assertTrue(page.isLast());
    }

    @Test
    void mapPreservesMetadata() {
        Page<Integer> page = Page.of(Arrays.asList(1, 2), 2, 2, 8);
        Page<String> mapped = page.map(String::valueOf);
        assertEquals(Arrays.asList("1", "2"), mapped.getContent());
        assertEquals(page.getPage(), mapped.getPage());
        assertEquals(page.getTotal(), mapped.getTotal());
        assertEquals(page.getTotalPages(), mapped.getTotalPages());
        assertThrows(IllegalArgumentException.class, () -> page.map(null));
    }

    @Test
    void explicitCoordinatesFactory() {
        Page<Integer> page = Page.of(List.of(1, 2, 3), 1, 3, 3);
        assertEquals(1, page.getPage());
        assertEquals(3, page.getSize());
        assertTrue(page.isLast());
    }
}
