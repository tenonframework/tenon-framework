package com.example.data.page;

import org.junit.jupiter.api.Test;
import org.tenonframework.data.page.Direction;
import org.tenonframework.data.page.PageRequest;
import org.tenonframework.data.page.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies clamping, offset arithmetic and derived requests.
 *
 * @author Tang
 */
class PageRequestTest {

    @Test
    void defaultsAndClamping() {
        assertEquals(1, PageRequest.of(1, 20).getPage());
        assertEquals(20, PageRequest.of(1, 20).getSize());
        assertEquals(1, PageRequest.of(0, 20).getPage());
        assertEquals(1, PageRequest.of(-5, 20).getPage());
        assertEquals(PageRequest.DEFAULT_SIZE, PageRequest.of(1, 0).getSize());
        assertEquals(PageRequest.DEFAULT_SIZE, PageRequest.of(1, -1).getSize());
        assertEquals(PageRequest.MAX_SIZE, PageRequest.of(1, 100000).getSize());
        assertEquals(5, PageRequest.of(1, 100000, 5).getSize());
        assertEquals(PageRequest.DEFAULT_SIZE, PageRequest.of(1, 0, 100).getSize());
        assertEquals(PageRequest.MAX_SIZE, PageRequest.of(1, 100000, 0).getSize());
        assertEquals(20, PageRequest.of(1, 20, 0).getSize());
    }

    @Test
    void offsetUsesLongArithmetic() {
        assertEquals(0L, PageRequest.of(1, 20).offset());
        assertEquals(60L, PageRequest.of(4, 20).offset());
        assertEquals(20L, PageRequest.of(4, 20).limit());
        assertEquals(80L, PageRequest.of(4, 20).endOffset());
        assertEquals(2147483646L, PageRequest.of(Integer.MAX_VALUE, 1).offset());
        assertEquals(6442450938L, PageRequest.of(Integer.MAX_VALUE, 3).offset());
        assertEquals(0L, PageRequest.of(0, 0).offset());
    }

    @Test
    void derivedRequestsKeepSizeAndSort() {
        Sort sort = Sort.parse("name:desc,id:asc");
        PageRequest first = PageRequest.of(3, 10, sort);
        assertEquals(4, first.next().getPage());
        assertEquals(2, first.previous().getPage());
        assertEquals(1, PageRequest.of(1, 10).previous().getPage());
        assertEquals(10, first.next().getSize());
        assertEquals(sort, first.next().getSort());
        assertEquals(7, first.withPage(7).getPage());
        assertEquals(50, first.withSize(50).getSize());
        assertEquals(Sort.by("age", Direction.DESC), first.withSort(Sort.by("age", Direction.DESC)).getSort());
        assertTrue(first.getSort().isSorted());
        assertFalse(first.withSort(null).getSort().isSorted());
        assertTrue(first.withSort(Sort.by("age")).getSort().isSorted());
        assertNotSame(first, first.withPage(1));
    }

    @Test
    void equalityAndToString() {
        assertEquals(PageRequest.of(2, 10), PageRequest.of(2, 10));
        assertEquals(PageRequest.of(2, 10).hashCode(), PageRequest.of(2, 10).hashCode());
        assertTrue(PageRequest.of(2, 10, Sort.by("id")).toString().contains("sort="));
        assertEquals(20, PageRequest.first(20).getSize());
        assertEquals(1, PageRequest.first(20).getPage());
    }
}
