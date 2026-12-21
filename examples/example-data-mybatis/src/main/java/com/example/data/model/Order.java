package com.example.data.model;

import java.math.BigDecimal;

/**
 * An order entity persisted in the secondary datasource (db2). Its structure is intentionally
 * different from {@link User} to demonstrate that each datasource owns an independent schema.
 *
 * @author Tang
 */
public class Order {

    private long id;
    private long userId;
    private BigDecimal amount;
    private String status;

    /**
     * Creates a new order.
     */
    public Order() {
    }

    /**
     * Creates a new order.
     * @param id the order id
     * @param userId the id of the user who placed the order
     * @param amount the order amount
     * @param status the order status
     */
    public Order(long id, long userId, BigDecimal amount, String status) {
        this.id = id;
        this.userId = userId;
        this.amount = amount;
        this.status = status;
    }

    /**
     * Returns the order id.
     * @return the id
     */
    public long getId() {
        return id;
    }

    /**
     * Sets the order id.
     * @param id the id
     */
    public void setId(long id) {
        this.id = id;
    }

    /**
     * Returns the id of the user who placed the order.
     * @return the userId
     */
    public long getUserId() {
        return userId;
    }

    /**
     * Sets the id of the user who placed the order.
     * @param userId the userId
     */
    public void setUserId(long userId) {
        this.userId = userId;
    }

    /**
     * Returns the order amount.
     * @return the amount
     */
    public BigDecimal getAmount() {
        return amount;
    }

    /**
     * Sets the order amount.
     * @param amount the amount
     */
    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    /**
     * Returns the order status.
     * @return the status
     */
    public String getStatus() {
        return status;
    }

    /**
     * Sets the order status.
     * @param status the status
     */
    public void setStatus(String status) {
        this.status = status;
    }
}
