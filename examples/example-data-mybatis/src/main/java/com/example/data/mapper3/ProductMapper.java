package com.example.data.mapper3;

import com.example.data.model.Product;

import java.util.List;

/**
 * MyBatis mapper for products, bound to the MySQL datasource (db3) through the
 * {@code com.example.data.mapper3} mapper package configured for that datasource.
 *
 * <p>SQL statements live in {@code classpath:mapper/db3/ProductMapper.xml}. The SQL targets the
 * {@code products} table in MySQL, whose columns differ from the {@code users} table in db1 and
 * the {@code orders} table in db2.</p>
 *
 * @author Tang
 */
public interface ProductMapper {

    /**
     * Inserts a product.
     * @param product the product
     * @return the affected row count
     */
    int insert(Product product);

    /**
     * Returns a product by id.
     * @param id the product id
     * @return the product
     */
    Product findById(long id);

    /**
     * Returns all products.
     * @return the products
     */
    List<Product> findAll();

    /**
     * Returns products in one category.
     * @param category the category
     * @return the products
     */
    List<Product> findByCategory(String category);

    /**
     * Deletes a product by id.
     * @param id the product id
     * @return the affected row count
     */
    int deleteById(long id);
}
