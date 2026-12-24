package org.tenonframework.data.page;

import org.tenonframework.core.tool.Assert;
import org.tenonframework.core.tool.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * An immutable, ordered collection of {@link Order} rules describing how a query is sorted.
 *
 * <p>Use {@link #parse(String)} to build a sort from a web parameter such as
 * {@code name:asc,createTime:desc}; use {@link #by(String, Direction)} to build one
 * programmatically. A {@code Sort} never generates SQL by itself: the data access layer
 * maps its logical property names to whitelisted columns.</p>
 *
 * @author Tang
 */
public final class Sort implements Iterable<Order> {

    private static final Sort UNSORTED = new Sort(Collections.emptyList());

    private final List<Order> orders;

    private Sort(List<Order> orders) {
        this.orders = Collections.unmodifiableList(new ArrayList<>(orders));
    }

    /**
     * Returns the empty sort.
     * @return the unsorted instance
     */
    public static Sort unsorted() {
        return UNSORTED;
    }

    /**
     * Creates an ascending sort for one property.
     * @param property the property name
     * @return the sort
     */
    public static Sort by(String property) {
        return of(Order.of(property));
    }

    /**
     * Creates a sort for one property and direction.
     * @param property the property name
     * @param direction the direction
     * @return the sort
     */
    public static Sort by(String property, Direction direction) {
        return of(Order.of(property, direction));
    }

    /**
     * Creates a sort from the given orders, preserving their sequence.
     * @param orders the orders
     * @return the sort
     */
    public static Sort of(Order... orders) {
        Assert.notEmpty(orders, "At least one order is required");
        return new Sort(java.util.Arrays.asList(orders));
    }

    /**
     * Creates a sort from the given orders, preserving their sequence.
     * @param orders the orders
     * @return the sort, {@link #unsorted()} for a null or empty list
     */
    public static Sort of(List<Order> orders) {
        if (orders == null || orders.isEmpty()) {
            return unsorted();
        }
        return new Sort(orders);
    }

    /**
     * Parses a compact sort expression such as {@code name:asc,createTime:desc}.
     *
     * <p>Segments are separated by commas; each segment is {@code property} or
     * {@code property:direction}. Empty segments are ignored. A missing direction means
     * {@link Direction#ASC}. Invalid property names or directions are rejected.</p>
     *
     * @param text the expression
     * @return the parsed sort, {@link #unsorted()} for blank text
     */
    public static Sort parse(String text) {
        if (!StringUtils.hasText(text)) {
            return unsorted();
        }
        List<Order> parsed = new ArrayList<>();
        for (String segment : text.split(",")) {
            String part = segment.trim();
            if (part.isEmpty()) {
                continue;
            }
            int colon = part.lastIndexOf(':');
            String property = colon < 0 ? part : part.substring(0, colon).trim();
            Direction direction = colon < 0
                    ? Direction.ASC
                    : Direction.from(part.substring(colon + 1));
            parsed.add(Order.of(property, direction));
        }
        return parsed.isEmpty() ? unsorted() : new Sort(parsed);
    }

    /**
     * Returns a copy with one more order appended.
     * @param property the property name
     * @param direction the direction
     * @return the new sort
     */
    public Sort and(String property, Direction direction) {
        List<Order> merged = new ArrayList<>(orders);
        merged.add(Order.of(property, direction));
        return new Sort(merged);
    }

    /**
     * Returns a copy with the orders of another sort appended.
     * @param other the other sort
     * @return the new sort
     */
    public Sort and(Sort other) {
        if (other == null || !other.isSorted()) {
            return this;
        }
        List<Order> merged = new ArrayList<>(orders);
        merged.addAll(other.orders);
        return new Sort(merged);
    }

    /**
     * Returns whether this sort contains at least one order.
     * @return {@code true} when sorted
     */
    public boolean isSorted() {
        return !orders.isEmpty();
    }

    /**
     * Returns the orders as an unmodifiable list.
     * @return the orders
     */
    public List<Order> getOrders() {
        return orders;
    }

    /**
     * Returns an unmodifiable iterator over the orders.
     * @return the iterator
     */
    @Override
    public Iterator<Order> iterator() {
        return orders.iterator();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Sort)) {
            return false;
        }
        return orders.equals(((Sort) obj).orders);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orders);
    }

    @Override
    public String toString() {
        return orders.toString();
    }
}
