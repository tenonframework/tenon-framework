package org.tenonframework.data.page;

import org.tenonframework.core.tool.Assert;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Stateless paging algorithms shared by {@link PageRequest}, {@link Page} and the data
 * access layer. All arithmetic is done in {@code long} where an {@code int} could overflow.
 *
 * @author Tang
 */
public final class Paging {

    /** Default radius of the navigation page window. */
    public static final int DEFAULT_NAV_RADIUS = 2;

    private Paging() {
    }

    /**
     * Computes the zero-based offset of a 1-based page.
     * @param page the page number, 1-based
     * @param size the page size
     * @return the offset, never negative
     */
    public static long offset(int page, int size) {
        if (page < 1 || size < 1) {
            return 0L;
        }
        return ((long) page - 1L) * size;
    }

    /**
     * Computes the number of pages for a total row count using {@code (total-1)/size+1},
     * which avoids the overflow of {@code (total+size-1)/size} for very large totals.
     *
     * @param total the total row count
     * @param size the page size
     * @return the page count, 0 for an empty result, capped at {@link Integer#MAX_VALUE}
     */
    public static int totalPages(long total, int size) {
        if (total <= 0 || size < 1) {
            return 0;
        }
        long pages = (total - 1L) / size + 1L;
        return pages > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) pages;
    }

    /**
     * Clamps a 1-based page number into the valid range.
     * @param page the requested page
     * @param totalPages the available page count
     * @return a page between 1 and {@code totalPages}, or 1 when there are no pages
     */
    public static int clampPage(int page, int totalPages) {
        if (page < 1 || totalPages < 1) {
            return 1;
        }
        return Math.min(page, totalPages);
    }

    /**
     * Computes the offset of the last page.
     * @param total the total row count
     * @param size the page size
     * @return the last page offset, 0 for an empty result
     */
    public static long lastOffset(long total, int size) {
        if (total <= 0 || size < 1) {
            return 0L;
        }
        return ((total - 1L) / size) * size;
    }

    /**
     * Builds a continuous navigation window centered on the current page. When the window
     * would overflow an end, it shifts towards the other end and then pads back, so that it
     * always contains up to {@code 2*radius+1} pages (or all pages when there are fewer).
     *
     * @param current the current 1-based page
     * @param totalPages the available page count
     * @param radius the number of pages on each side, negative values yield an empty window
     * @return the page numbers in ascending order
     */
    public static int[] window(int current, int totalPages, int radius) {
        if (totalPages < 1 || radius < 0) {
            return new int[0];
        }
        int center = clampPage(current, totalPages);
        long start = (long) center - radius;
        long end = (long) center + radius;
        if (start < 1L) {
            end += 1L - start;
            start = 1L;
        }
        if (end > totalPages) {
            start -= end - totalPages;
            end = totalPages;
        }
        if (start < 1L) {
            start = 1L;
        }
        int length = (int) (end - start + 1L);
        int[] pages = new int[length];
        for (int i = 0; i < length; i++) {
            pages[i] = (int) (start + i);
        }
        return pages;
    }

    /**
     * Applies a {@link PageRequest} to an in-memory list and returns an unmodifiable copy
     * of the requested slice. An offset beyond the source returns an empty list.
     *
     * @param source the source list
     * @param request the page request
     * @param <T> the element type
     * @return the unmodifiable slice
     */
    public static <T> List<T> slice(List<T> source, PageRequest request) {
        Assert.notNull(source, "Source list must not be null");
        Assert.notNull(request, "Page request must not be null");
        long offset = request.offset();
        if (source.isEmpty() || offset >= source.size()) {
            return Collections.emptyList();
        }
        int from = (int) offset;
        int to = (int) Math.min(offset + request.limit(), (long) source.size());
        return Collections.unmodifiableList(new ArrayList<>(source.subList(from, to)));
    }

    /**
     * Stably sorts a copy of the list and returns it unmodifiable. A null comparator
     * requests natural ordering.
     *
     * @param source the source list
     * @param comparator the comparator, may be {@code null}
     * @param <T> the element type
     * @return the unmodifiable sorted copy
     */
    public static <T> List<T> sort(List<T> source, Comparator<? super T> comparator) {
        Assert.notNull(source, "Source list must not be null");
        List<T> copy = new ArrayList<>(source);
        copy.sort(comparator);
        return Collections.unmodifiableList(copy);
    }
}
