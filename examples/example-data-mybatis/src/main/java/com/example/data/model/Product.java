package com.example.data.model;

import java.math.BigDecimal;

/**
 * A product entity persisted in the MySQL datasource (db3). Its structure differs from both
 * {@link User} in db1 and {@link Order} in db2, demonstrating that a third datasource can own yet
 * another independent schema.
 *
 * @author Tang
 */
public class Product {

    private long id;
    private String name;
    private String category;
    private BigDecimal price;
    private int stock;

    /**
     * Creates a new product.
     */
    public Product() {
    }

    /**
     * Creates a new product.
     * @param id the product id
     * @param name the product name
     * @param category the product category
     * @param price the product price
     * @param stock the stock quantity
     */
    public Product(long id, String name, String category, BigDecimal price, int stock) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
        this.stock = stock;
    }

    /**
     * Returns the product id.
     * @return the id
     */
    public long getId() {
        return id;
    }

    /**
     * Sets the product id.
     * @param id the id
     */
    public void setId(long id) {
        this.id = id;
    }

    /**
     * Returns the product name.
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the product name.
     * @param name the name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Returns the product category.
     * @return the category
     */
    public String getCategory() {
        return category;
    }

    /**
     * Sets the product category.
     * @param category the category
     */
    public void setCategory(String category) {
        this.category = category;
    }

    /**
     * Returns the product price.
     * @return the price
     */
    public BigDecimal getPrice() {
        return price;
    }

    /**
     * Sets the product price.
     * @param price the price
     */
    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    /**
     * Returns the stock quantity.
     * @return the stock
     */
    public int getStock() {
        return stock;
    }

    /**
     * Sets the stock quantity.
     * @param stock the stock
     */
    public void setStock(int stock) {
        this.stock = stock;
    }
}
