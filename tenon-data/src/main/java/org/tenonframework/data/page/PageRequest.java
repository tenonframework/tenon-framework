package org.tenonframework.data.page;

import java.util.Objects;

/**
 * An immutable paging request: a 1-based page number, a page size and an optional
 * {@link Sort}. Invalid values are clamped rather than rejected so that the object can be
 * built directly from web query parameters.
 *
 * <p>Clamping rules: {@code page < 1} becomes 1, {@code size < 1} becomes
 * {@link #DEFAULT_SIZE}, and {@code size > maxSize} becomes {@code maxSize}.</p>
 *
 * @author Tang
 */
public final class PageRequest {

    /** Default first page number. */
    public static final int DEFAULT_PAGE = 1;

    /** Default page size. */
    public static final int DEFAULT_SIZE = 20;

    /** Default upper bound for the page size. */
    public static final int MAX_SIZE = 1000;

    private final int page;
    private final int size;
    private final Sort sort;

    private PageRequest(int page, int size, Sort sort) {
        this.page = page;
        this.size = size;
        this.sort = sort;
    }

    /**
     * Creates a request with no sorting and the default size cap.
     * @param page the 1-based page number
     * @param size the page size
     * @return the request
     */
    public static PageRequest of(int page, int size) {
        return of(page, size, MAX_SIZE, Sort.unsorted());
    }

    /**
     * Creates a request with a custom size cap and no sorting.
     * @param page the 1-based page number
     * @param size the page size
     * @param maxSize the upper bound for the page size
     * @return the request
     */
    public static PageRequest of(int page, int size, int maxSize) {
        return of(page, size, maxSize, Sort.unsorted());
    }

    /**
     * Creates a request with sorting and the default size cap.
     * @param page the 1-based page number
     * @param size the page size
     * @param sort the sort, {@code null} means unsorted
     * @return the request
     */
    public static PageRequest of(int page, int size, Sort sort) {
        return of(page, size, MAX_SIZE, sort);
    }

    /**
     * Creates a request with all options.
     * @param page the 1-based page number
     * @param size the page size
     * @param maxSize the upper bound for the page size, values below 1 use {@link #MAX_SIZE}
     * @param sort the sort, {@code null} means unsorted
     * @return the request
     */
    public static PageRequest of(int page, int size, int maxSize, Sort sort) {
        int cap = maxSize < 1 ? MAX_SIZE : maxSize;
        int effectiveSize = size < 1 ? Math.min(DEFAULT_SIZE, cap) : Math.min(size, cap);
        int effectivePage = page < 1 ? DEFAULT_PAGE : page;
        return new PageRequest(effectivePage, effectiveSize,
                sort == null ? Sort.unsorted() : sort);
    }

    /**
     * Creates a request for the first page of the given size.
     * @param size the page size
     * @return the request
     */
    public static PageRequest first(int size) {
        return of(DEFAULT_PAGE, size);
    }

    /**
     * Returns a request for the next page, keeping size and sort.
     * @return the next request
     */
    public PageRequest next() {
        return of(page + 1, size, MAX_SIZE, sort);
    }

    /**
     * Returns a request for the previous page, never going below page 1.
     * @return the previous request
     */
    public PageRequest previous() {
        return of(Math.max(DEFAULT_PAGE, page - 1), size, MAX_SIZE, sort);
    }

    /**
     * Returns a copy with another page number.
     * @param newPage the page number
     * @return the new request
     */
    public PageRequest withPage(int newPage) {
        return of(newPage, size, MAX_SIZE, sort);
    }

    /**
     * Returns a copy with another page size.
     * @param newSize the page size
     * @return the new request
     */
    public PageRequest withSize(int newSize) {
        return of(page, newSize, MAX_SIZE, sort);
    }

    /**
     * Returns a copy with another sort.
     * @param newSort the sort, {@code null} means unsorted
     * @return the new request
     */
    public PageRequest withSort(Sort newSort) {
        return of(page, size, MAX_SIZE, newSort);
    }

    /**
     * Returns the zero-based offset of this page.
     * @return the offset
     */
    public long offset() {
        return Paging.offset(page, size);
    }

    /**
     * Returns the maximum number of rows this page can hold.
     * @return the limit, equal to {@link #getSize()}
     */
    public int limit() {
        return size;
    }

    /**
     * Returns the exclusive end offset of this page.
     * @return the end offset
     */
    public long endOffset() {
        return offset() + size;
    }

    /**
     * Returns the 1-based page number.
     * @return the page number
     */
    public int getPage() {
        return page;
    }

    /**
     * Returns the page size.
     * @return the page size
     */
    public int getSize() {
        return size;
    }

    /**
     * Returns the requested sort, never {@code null}.
     * @return the sort
     */
    public Sort getSort() {
        return sort;
    }

    /**
     * Returns the zero-based offset, exposed as a bean property for mapper parameters.
     * @return the offset
     */
    public long getOffset() {
        return offset();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof PageRequest)) {
            return false;
        }
        PageRequest other = (PageRequest) obj;
        return page == other.page && size == other.size && sort.equals(other.sort);
    }

    @Override
    public int hashCode() {
        return Objects.hash(page, size, sort);
    }

    @Override
    public String toString() {
        return "PageRequest{page=" + page + ", size=" + size + ", offset=" + offset()
                + ", sort=" + sort + '}';
    }
}
