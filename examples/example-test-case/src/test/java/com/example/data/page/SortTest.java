package com.example.data.page;

import org.junit.jupiter.api.Test;
import org.tenonframework.data.page.Direction;
import org.tenonframework.data.page.Order;
import org.tenonframework.data.page.Sort;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies sort parsing, direction aliases and immutability.
 *
 * @author Tang
 */
class SortTest {

    @Test
    void directionAliases() {
        assertEquals(Direction.ASC, Direction.from(null));
        assertEquals(Direction.ASC, Direction.from("  "));
        assertEquals(Direction.ASC, Direction.from("asc"));
        assertEquals(Direction.ASC, Direction.from("ASCENDING"));
        assertEquals(Direction.ASC, Direction.from("up"));
        assertEquals(Direction.DESC, Direction.from("desc"));
        assertEquals(Direction.DESC, Direction.from("Descending"));
        assertEquals(Direction.DESC, Direction.from("DOWN"));
        assertTrue(Direction.ASC.isAscending());
        assertFalse(Direction.DESC.isAscending());
        assertThrows(IllegalArgumentException.class, () -> Direction.from("sideways"));
    }

    @Test
    void orderValidationAndAccessors() {
        Order order = Order.of("userName", Direction.DESC);
        assertEquals("userName", order.getProperty());
        assertEquals("DESC", order.getDirection());
        assertEquals(Direction.DESC, order.direction());
        assertFalse(order.isAscending());
        assertEquals("id:asc", Order.of("id").toString());
        assertEquals("id:desc", Order.of("id").withDirection(Direction.DESC).toString());
        assertEquals(Order.of("id"), Order.of("id", Direction.ASC));
        assertThrows(IllegalArgumentException.class, () -> Order.of("  "));
        assertThrows(IllegalArgumentException.class, () -> Order.of("name;drop table"));
        assertThrows(IllegalArgumentException.class, () -> Order.of("name", null));
    }

    @Test
    void parseCompactExpression() {
        assertEquals(Sort.unsorted(), Sort.parse(null));
        assertEquals(Sort.unsorted(), Sort.parse("  "));
        assertEquals(Sort.unsorted(), Sort.parse(" , , "));
        Sort sort = Sort.parse("name:asc, createTime:desc ,id");
        assertEquals(3, sort.getOrders().size());
        assertEquals(Order.of("name", Direction.ASC), sort.getOrders().get(0));
        assertEquals(Order.of("createTime", Direction.DESC), sort.getOrders().get(1));
        assertEquals(Order.of("id", Direction.ASC), sort.getOrders().get(2));
        assertTrue(sort.isSorted());
        assertThrows(IllegalArgumentException.class, () -> Sort.parse("name:sideways"));
        assertThrows(IllegalArgumentException.class, () -> Sort.parse("bad name"));
    }

    @Test
    void factoriesAndComposition() {
        assertEquals(Sort.of(Order.of("name")), Sort.by("name"));
        assertEquals(Sort.of(Order.of("name", Direction.DESC)), Sort.by("name", Direction.DESC));
        assertFalse(Sort.unsorted().isSorted());
        assertFalse(Sort.of((List<Order>) null).isSorted());
        Sort combined = Sort.by("name").and("id", Direction.DESC).and(Sort.by("age"));
        assertEquals(Arrays.asList("name", "id", "age"), properties(combined));
        assertEquals(Sort.by("name"), Sort.by("name").and(Sort.unsorted()));
        assertEquals("[name:asc, id:desc, age:asc]", combined.toString());
        Iterator<Order> iterator = combined.iterator();
        assertTrue(iterator.hasNext());
        assertEquals("name", iterator.next().getProperty());
        assertThrows(UnsupportedOperationException.class, iterator::remove);
    }

    @Test
    void defensiveCopyOfOrderList() {
        List<Order> source = new ArrayList<>();
        source.add(Order.of("name"));
        Sort sort = Sort.of(source);
        source.add(Order.of("id"));
        assertEquals(1, sort.getOrders().size());
        assertThrows(UnsupportedOperationException.class, () -> sort.getOrders().add(Order.of("id")));
    }

    private static List<String> properties(Sort sort) {
        List<String> names = new ArrayList<>();
        for (Order order : sort) {
            names.add(order.getProperty());
        }
        return names;
    }
}
