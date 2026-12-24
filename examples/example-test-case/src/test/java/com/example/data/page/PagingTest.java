package com.example.data.page;

import org.junit.jupiter.api.Test;
import org.tenonframework.data.page.PageRequest;
import org.tenonframework.data.page.Paging;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the stateless paging algorithms, especially overflow and window edges.
 *
 * @author Tang
 */
class PagingTest {

    @Test
    void offsetAndTotalPages() {
        assertEquals(0L, Paging.offset(1, 10));
        assertEquals(90L, Paging.offset(10, 10));
        assertEquals(0L, Paging.offset(0, 10));
        assertEquals(0L, Paging.offset(3, 0));
        assertEquals(6442450938L, Paging.offset(Integer.MAX_VALUE, 3));

        assertEquals(0, Paging.totalPages(0, 10));
        assertEquals(0, Paging.totalPages(-5, 10));
        assertEquals(0, Paging.totalPages(10, 0));
        assertEquals(1, Paging.totalPages(1, 10));
        assertEquals(1, Paging.totalPages(10, 10));
        assertEquals(2, Paging.totalPages(11, 10));
        assertEquals(3, Paging.totalPages(25, 10));
        assertEquals(Integer.MAX_VALUE, Paging.totalPages(Long.MAX_VALUE, 1));
        assertEquals(Integer.MAX_VALUE, Paging.totalPages(Long.MAX_VALUE, Integer.MAX_VALUE));
    }

    @Test
    void clampPageAndLastOffset() {
        assertEquals(1, Paging.clampPage(-3, 5));
        assertEquals(1, Paging.clampPage(0, 5));
        assertEquals(3, Paging.clampPage(3, 5));
        assertEquals(5, Paging.clampPage(99, 5));
        assertEquals(1, Paging.clampPage(9, 0));

        assertEquals(0L, Paging.lastOffset(0, 10));
        assertEquals(0L, Paging.lastOffset(9, 10));
        assertEquals(0L, Paging.lastOffset(10, 10));
        assertEquals(10L, Paging.lastOffset(11, 10));
        assertEquals(20L, Paging.lastOffset(25, 10));
    }

    @Test
    void windowCoversCenterAndPadsAtEdges() {
        assertArrayEquals(new int[]{3, 4, 5, 6, 7}, Paging.window(5, 10, 2));
        assertArrayEquals(new int[]{1, 2, 3, 4, 5}, Paging.window(1, 10, 2));
        assertArrayEquals(new int[]{6, 7, 8, 9, 10}, Paging.window(10, 10, 2));
        assertArrayEquals(new int[]{1, 2, 3}, Paging.window(2, 3, 2));
        assertArrayEquals(new int[]{1}, Paging.window(1, 1, 2));
        assertArrayEquals(new int[]{5}, Paging.window(5, 10, 0));
        assertArrayEquals(new int[0], Paging.window(1, 0, 2));
        assertArrayEquals(new int[0], Paging.window(1, 10, -1));
        assertArrayEquals(new int[]{1, 2, 3, 4, 5}, Paging.window(3, 5, Integer.MAX_VALUE));
    }

    @Test
    void sliceReturnsUnmodifiableCopy() {
        List<Integer> source = new ArrayList<>(Arrays.asList(1, 2, 3, 4, 5, 6, 7));
        assertEquals(Arrays.asList(3, 4), Paging.slice(source, PageRequest.of(2, 2)));
        assertEquals(Arrays.asList(7), Paging.slice(source, PageRequest.of(4, 2)));
        assertEquals(Collections.emptyList(), Paging.slice(source, PageRequest.of(100, 2)));
        assertEquals(Collections.emptyList(), Paging.slice(Collections.emptyList(), PageRequest.of(1, 2)));
        List<Integer> slice = Paging.slice(source, PageRequest.of(1, 2));
        assertThrows(UnsupportedOperationException.class, () -> slice.add(9));
        source.set(0, 99);
        assertEquals(1, slice.get(0));
        assertThrows(IllegalArgumentException.class, () -> Paging.slice(null, PageRequest.of(1, 2)));
    }

    @Test
    void sortIsStableAndDoesNotMutateSource() {
        List<Integer> source = new ArrayList<>(Arrays.asList(3, 1, 2, 1));
        List<Integer> sorted = Paging.sort(source, Comparator.naturalOrder());
        assertEquals(Arrays.asList(1, 1, 2, 3), sorted);
        assertEquals(Arrays.asList(3, 1, 2, 1), source);
        assertThrows(UnsupportedOperationException.class, () -> sorted.add(9));
        assertEquals(Arrays.asList(1, 2, 3), Paging.sort(Arrays.asList(3, 2, 1), null));
        assertTrue(Paging.sort(Collections.<Integer>emptyList(), null).isEmpty());
    }
}
