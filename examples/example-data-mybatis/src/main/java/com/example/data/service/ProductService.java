package com.example.data.service;

import com.example.data.mapper3.ProductMapper;
import com.example.data.model.Product;
import com.google.inject.Inject;
import org.tenonframework.aop.mark.Transactional;
import org.tenonframework.ioc.mark.Component;

import java.util.List;

/**
 * Service layer for the MySQL datasource (db3). The injected {@link ProductMapper} is declared in
 * the mapper package bound to db3, so every call routes to that datasource's session automatically.
 *
 * @author Tang
 */
@Component
public class ProductService {

    @Inject
    private ProductMapper productMapper;

    /**
     * Returns all products.
     * @return the products
     */
    public List<Product> findAll() {
        return productMapper.findAll();
    }

    /**
     * Returns products in one category.
     * @param category the category
     * @return the products
     */
    public List<Product> findByCategory(String category) {
        return productMapper.findByCategory(category);
    }

    /**
     * Saves a product in a transaction opened on db3.
     * @param product the product
     * @return the affected row count
     */
    @Transactional
    public int save(Product product) {
        return productMapper.insert(product);
    }

    /**
     * Saves a product then forces a rollback to demonstrate transaction control on db3.
     * @param product the product
     * @return never returns normally
     */
    @Transactional
    public int saveAndRollback(Product product) {
        productMapper.insert(product);
        throw new IllegalStateException("deliberate rollback on db3");
    }
}
