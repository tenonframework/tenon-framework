package org.tenonframework.data.mybatis.page;

import org.tenonframework.core.tool.Assert;
import org.tenonframework.data.page.Order;
import org.tenonframework.data.page.Sort;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Builds a safe {@code ORDER BY} fragment from a {@link Sort} and a whitelist of allowed
 * columns.
 *
 * <p>The framework does not rewrite SQL. The returned string is meant to be passed as a
 * mapper parameter and referenced with MyBatis {@code ${orderBy}} (column names cannot be
 * bound with {@code #{}}). Because the value is produced exclusively from the whitelist,
 * nothing supplied by a client ever reaches the SQL text. Never pass a raw request
 * parameter as {@code ${orderBy}}.</p>
 *
 * @author Tang
 */
public final class OrderBy {

    /** Only simple identifiers are accepted as column names. */
    private static final Pattern COLUMN = Pattern.compile("[A-Za-z0-9_]+");

    private OrderBy() {
    }

    /**
     * Builds the fragment for the given sort.
     *
     * @param sort the requested sort, {@code null} or unsorted yields an empty string
     * @param allowedColumns mapping of logical property name to database column
     * @return {@code ORDER BY col ASC, col2 DESC} or an empty string
     * @throws IllegalArgumentException when a property is not whitelisted or a column is illegal
     */
    public static String of(Sort sort, Map<String, String> allowedColumns) {
        Assert.notNull(allowedColumns, "Allowed columns must not be null");
        if (sort == null || !sort.isSorted()) {
            return "";
        }
        StringBuilder sql = new StringBuilder("ORDER BY ");
        for (Order order : sort.getOrders()) {
            String column = allowedColumns.get(order.getProperty());
            if (column == null) {
                throw new IllegalArgumentException(
                        "Sorting by '" + order.getProperty() + "' is not allowed");
            }
            if (!COLUMN.matcher(column).matches()) {
                throw new IllegalArgumentException("Illegal column name: " + column);
            }
            if (sql.length() > "ORDER BY ".length()) {
                sql.append(", ");
            }
            sql.append(column).append(' ').append(order.getDirection());
        }
        return sql.toString();
    }

    /**
     * Builds the fragment and appends a tie breaker column when it is not already present.
     * Appending a unique key keeps paging stable when the requested sort is not unique.
     *
     * @param sort the requested sort
     * @param allowedColumns mapping of logical property name to database column
     * @param tieBreakerProperty the logical property of the unique key, may be {@code null}
     * @return the fragment or an empty string
     * @throws IllegalArgumentException when a property is not whitelisted or a column is illegal
     */
    public static String of(Sort sort, Map<String, String> allowedColumns,
                            String tieBreakerProperty) {
        String fragment = of(sort, allowedColumns);
        if (tieBreakerProperty == null || tieBreakerProperty.trim().isEmpty()) {
            return fragment;
        }
        String column = allowedColumns.get(tieBreakerProperty.trim());
        if (column == null) {
            throw new IllegalArgumentException(
                    "Tie breaker '" + tieBreakerProperty + "' is not whitelisted");
        }
        if (!COLUMN.matcher(column).matches()) {
            throw new IllegalArgumentException("Illegal column name: " + column);
        }
        if (sort != null) {
            for (Order order : sort.getOrders()) {
                if (order.getProperty().equals(tieBreakerProperty.trim())) {
                    return fragment;
                }
            }
        }
        if (fragment.isEmpty()) {
            return "ORDER BY " + column + " ASC";
        }
        return fragment + ", " + column + " ASC";
    }
}
