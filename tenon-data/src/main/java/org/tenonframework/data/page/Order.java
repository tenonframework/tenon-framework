package org.tenonframework.data.page;

import org.tenonframework.core.tool.Assert;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An immutable single sorting rule: a logical property name plus a {@link Direction}.
 *
 * <p>The property is a logical name such as {@code userName}, not a database column. Mapping
 * to columns is the responsibility of the data access layer, which must use a whitelist.</p>
 *
 * @author Tang
 */
public final class Order {

    /** Property names are restricted to letters, digits, underscores and dots. */
    private static final Pattern PROPERTY = Pattern.compile("[A-Za-z0-9_.]+");

    private final String property;
    private final Direction direction;

    private Order(String property, Direction direction) {
        this.property = property;
        this.direction = direction;
    }

    /**
     * Creates an ascending order for the property.
     * @param property the logical property name
     * @return the order
     */
    public static Order of(String property) {
        return of(property, Direction.ASC);
    }

    /**
     * Creates an order for the property and direction.
     * @param property the logical property name
     * @param direction the direction
     * @return the order
     */
    public static Order of(String property, Direction direction) {
        Assert.hasText(property, "Sort property must not be blank");
        Assert.notNull(direction, "Sort direction must not be null");
        String name = property.trim();
        Assert.isTrue(PROPERTY.matcher(name).matches(),
                "Illegal sort property: " + property);
        return new Order(name, direction);
    }

    /**
     * Returns the logical property name.
     * @return the property name
     */
    public String getProperty() {
        return property;
    }

    /**
     * Returns the direction name as a string ({@code ASC} or {@code DESC}).
     *
     * <p>A string is exposed instead of the enum so that JSON output stays readable even
     * when {@code web.serialization.enum-as-name} is disabled and enums are written as
     * ordinals. Use {@link #direction()} to obtain the typed value.</p>
     * @return the direction name
     */
    public String getDirection() {
        return direction.name();
    }

    /**
     * Returns the typed direction.
     * @return the direction
     */
    public Direction direction() {
        return direction;
    }

    /**
     * Returns whether this order is ascending.
     * @return {@code true} for ascending
     */
    public boolean isAscending() {
        return direction.isAscending();
    }

    /**
     * Returns a copy of this order with another direction.
     * @param newDirection the new direction
     * @return the new order
     */
    public Order withDirection(Direction newDirection) {
        Assert.notNull(newDirection, "Sort direction must not be null");
        return new Order(property, newDirection);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Order)) {
            return false;
        }
        Order other = (Order) obj;
        return property.equals(other.property) && direction == other.direction;
    }

    @Override
    public int hashCode() {
        return Objects.hash(property, direction);
    }

    @Override
    public String toString() {
        return property + ":" + direction.name().toLowerCase();
    }
}
