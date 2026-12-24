package org.tenonframework.data.page;

import org.tenonframework.core.tool.Assert;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * An immutable page of results together with its paging metadata. Derived values are exposed
 * as JavaBean getters so that the web layer can serialize the object without any additional
 * mapping or annotations.
 *
 * <p>{@link #hasNext()} and {@link #hasPrevious()} are plain methods, not {@code get}/{@code is}
 * getters, and therefore are not part of the JSON output.</p>
 *
 * @param <T> the element type
 * @author Tang
 */
public final class Page<T> {

    private final List<T> content;
    private final PageRequest request;
    private final long total;
    private final int totalPages;

    private Page(List<T> content, PageRequest request, long total, int totalPages) {
        this.content = content;
        this.request = request;
        this.total = total;
        this.totalPages = totalPages;
    }

    /**
     * Creates a page from a batch of rows, the originating request and the total row count.
     * @param content the rows of this page, {@code null} is treated as empty
     * @param request the page request
     * @param total the total row count, negative values are treated as zero
     * @param <T> the element type
     * @return the page
     */
    public static <T> Page<T> of(List<T> content, PageRequest request, long total) {
        Assert.notNull(request, "Page request must not be null");
        List<T> rows = content == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(content));
        long effectiveTotal = Math.max(0L, total);
        return new Page<>(rows, request, effectiveTotal,
                Paging.totalPages(effectiveTotal, request.getSize()));
    }

    /**
     * Creates a page from explicit page coordinates.
     * @param content the rows of this page
     * @param page the 1-based page number
     * @param size the page size
     * @param total the total row count
     * @param <T> the element type
     * @return the page
     */
    public static <T> Page<T> of(List<T> content, int page, int size, long total) {
        return of(content, PageRequest.of(page, size), total);
    }

    /**
     * Creates an empty page for the request.
     * @param request the page request
     * @param <T> the element type
     * @return the empty page
     */
    public static <T> Page<T> empty(PageRequest request) {
        return of(Collections.emptyList(), request, 0L);
    }

    /**
     * Returns the rows of this page as an unmodifiable list, never {@code null}.
     * @return the content
     */
    public List<T> getContent() {
        return content;
    }

    /**
     * Returns the 1-based page number.
     * @return the page number
     */
    public int getPage() {
        return request.getPage();
    }

    /**
     * Returns the page size.
     * @return the page size
     */
    public int getSize() {
        return request.getSize();
    }

    /**
     * Returns the total row count.
     * @return the total
     */
    public long getTotal() {
        return total;
    }

    /**
     * Returns the total number of pages.
     * @return the page count
     */
    public int getTotalPages() {
        return totalPages;
    }

    /**
     * Returns the zero-based offset of this page.
     * @return the offset
     */
    public long getOffset() {
        return request.offset();
    }

    /**
     * Returns the number of rows actually present on this page.
     * @return the row count
     */
    public int getNumberOfElements() {
        return content.size();
    }

    /**
     * Returns the navigation window around this page.
     * @return the page numbers
     */
    public int[] getNavPages() {
        return Paging.window(request.getPage(), totalPages, Paging.DEFAULT_NAV_RADIUS);
    }

    /**
     * Returns the sort attached to the originating request.
     * @return the sort, never {@code null}
     */
    public Sort getSort() {
        return request.getSort();
    }

    /**
     * Returns whether this is the first page.
     * @return {@code true} for the first page
     */
    public boolean isFirst() {
        return request.getPage() <= 1;
    }

    /**
     * Returns whether this is the last page, including the empty result case.
     * @return {@code true} for the last page
     */
    public boolean isLast() {
        return totalPages == 0 || request.getPage() >= totalPages;
    }

    /**
     * Returns whether this page holds no rows.
     * @return {@code true} when empty
     */
    public boolean isEmpty() {
        return content.isEmpty();
    }

    /**
     * Returns whether a following page exists.
     * @return {@code true} when a next page exists
     */
    public boolean hasNext() {
        return request.getPage() < totalPages;
    }

    /**
     * Returns whether a preceding page exists.
     * @return {@code true} when a previous page exists
     */
    public boolean hasPrevious() {
        return request.getPage() > 1;
    }

    /**
     * Maps the content while preserving paging metadata.
     * @param mapper the element mapper
     * @param <R> the target element type
     * @return the mapped page
     */
    public <R> Page<R> map(Function<? super T, ? extends R> mapper) {
        Assert.notNull(mapper, "Mapper must not be null");
        List<R> mapped = new ArrayList<>(content.size());
        for (T element : content) {
            mapped.add(mapper.apply(element));
        }
        return new Page<>(Collections.unmodifiableList(mapped), request, total, totalPages);
    }

    @Override
    public String toString() {
        return "Page{page=" + getPage() + ", size=" + getSize() + ", total=" + total
                + ", totalPages=" + totalPages + ", elements=" + content.size() + '}';
    }
}
