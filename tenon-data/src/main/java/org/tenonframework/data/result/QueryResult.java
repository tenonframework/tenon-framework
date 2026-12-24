package org.tenonframework.data.result;

import org.tenonframework.core.tool.Assert;
import org.tenonframework.data.page.Page;
import org.tenonframework.data.page.PageRequest;
import org.tenonframework.data.page.Sort;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * An immutable carrier for the outcome of a query: the returned rows, the total hit count,
 * the originating paging request, the elapsed time and optional extra metadata.
 *
 * <p>This type deliberately carries no {@code code} or {@code message} fields. It describes
 * data, not an API response envelope. Use {@link #asPage()} when a paging view is needed;
 * the two types do not duplicate the row list.</p>
 *
 * @param <T> the row type
 * @author Tang
 */
public final class QueryResult<T> {

    /** Sentinel for a query that did not count the total number of hits. */
    public static final long UNKNOWN_TOTAL = -1L;

    private final List<T> rows;
    private final long total;
    private final PageRequest request;
    private final long elapsedMillis;
    private final Map<String, Object> metadata;

    private QueryResult(List<T> rows, long total, PageRequest request,
                        long elapsedMillis, Map<String, Object> metadata) {
        this.rows = rows;
        this.total = total;
        this.request = request;
        this.elapsedMillis = elapsedMillis;
        this.metadata = metadata;
    }

    /**
     * Creates a result with a known total and no timing or metadata.
     * @param rows the returned rows, {@code null} is treated as empty
     * @param request the page request
     * @param total the total hit count, or {@link #UNKNOWN_TOTAL}
     * @param <T> the row type
     * @return the result
     */
    public static <T> QueryResult<T> of(List<T> rows, PageRequest request, long total) {
        return of(rows, request, total, 0L, null);
    }

    /**
     * Creates a fully populated result.
     * @param rows the returned rows, {@code null} is treated as empty
     * @param request the page request
     * @param total the total hit count, or {@link #UNKNOWN_TOTAL}
     * @param elapsedMillis the query elapsed time in milliseconds, negative values become 0
     * @param metadata extra metadata, {@code null} is treated as empty
     * @param <T> the row type
     * @return the result
     */
    public static <T> QueryResult<T> of(List<T> rows, PageRequest request, long total,
                                        long elapsedMillis, Map<String, Object> metadata) {
        Assert.notNull(request, "Page request must not be null");
        List<T> copy = rows == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(rows));
        Map<String, Object> extras = metadata == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
        return new QueryResult<>(copy, total < 0 ? UNKNOWN_TOTAL : total, request,
                Math.max(0L, elapsedMillis), extras);
    }

    /**
     * Creates an empty result with a known total of zero.
     * @param request the page request
     * @param <T> the row type
     * @return the empty result
     */
    public static <T> QueryResult<T> empty(PageRequest request) {
        return of(Collections.emptyList(), request, 0L);
    }

    /**
     * Returns a copy with one more metadata entry.
     * @param key the key
     * @param value the value
     * @return the new result
     */
    public QueryResult<T> withMetadata(String key, Object value) {
        Assert.hasText(key, "Metadata key must not be blank");
        Map<String, Object> extras = new LinkedHashMap<>(metadata);
        extras.put(key, value);
        return new QueryResult<>(rows, total, request, elapsedMillis,
                Collections.unmodifiableMap(extras));
    }

    /**
     * Returns a copy with an elapsed time.
     * @param millis the elapsed time in milliseconds
     * @return the new result
     */
    public QueryResult<T> withElapsedMillis(long millis) {
        return new QueryResult<>(rows, total, request, Math.max(0L, millis), metadata);
    }

    /**
     * Converts this result into a paging view.
     *
     * @return the page
     * @throws IllegalStateException when the total was never counted
     */
    public Page<T> asPage() {
        if (total == UNKNOWN_TOTAL) {
            throw new IllegalStateException("Cannot build a page from an unknown total");
        }
        return Page.of(rows, request, total);
    }

    /**
     * Maps the rows while preserving all other fields.
     * @param mapper the row mapper
     * @param <R> the target row type
     * @return the mapped result
     */
    public <R> QueryResult<R> map(Function<? super T, ? extends R> mapper) {
        Assert.notNull(mapper, "Mapper must not be null");
        List<R> mapped = new ArrayList<>(rows.size());
        for (T row : rows) {
            mapped.add(mapper.apply(row));
        }
        return new QueryResult<>(Collections.unmodifiableList(mapped), total, request,
                elapsedMillis, metadata);
    }

    /**
     * Returns the rows as an unmodifiable list, never {@code null}.
     * @return the rows
     */
    public List<T> getRows() {
        return rows;
    }

    /**
     * Returns the total hit count, or {@link #UNKNOWN_TOTAL}.
     * @return the total
     */
    public long getTotal() {
        return total;
    }

    /**
     * Returns the 1-based page number of the originating request.
     * @return the page number
     */
    public int getPage() {
        return request.getPage();
    }

    /**
     * Returns the page size of the originating request.
     * @return the page size
     */
    public int getSize() {
        return request.getSize();
    }

    /**
     * Returns the sort of the originating request.
     * @return the sort, never {@code null}
     */
    public Sort getSort() {
        return request.getSort();
    }

    /**
     * Returns the query elapsed time in milliseconds.
     * @return the elapsed time
     */
    public long getElapsedMillis() {
        return elapsedMillis;
    }

    /**
     * Returns the extra metadata as an unmodifiable map, never {@code null}.
     * @return the metadata
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }

    @Override
    public String toString() {
        return "QueryResult{rows=" + rows.size() + ", total=" + total
                + ", page=" + getPage() + ", size=" + getSize()
                + ", elapsedMillis=" + elapsedMillis + ", metadata=" + metadata + '}';
    }
}
