package com.example.data.mapper3;

import com.example.data.model.Product;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * MyBatis mapper for products, bound to the MySQL datasource (db3) through the
 * {@code com.example.data.mapper3} mapper package configured for that datasource.
 *
 * <p>The SQL targets the {@code products} table in MySQL, whose columns differ from the
 * {@code users} table in db1 and the {@code orders} table in db2.</p>
 *
 * @author Tang
 */
public interface ProductMapper {

    /**
     * Inserts a product.
     * @param product the product
     * @return the affected row count
     */
    @Insert("INSERT INTO products(id, name, category, price, stock) "
            + "VALUES(#{id}, #{name}, #{category}, #{price}, #{stock})")
    int insert(Product product);

    /**
     * Returns a product by id.
     * @param id the product id
     * @return the product
     */
    @Select("SELECT id, name, category, price, stock FROM products WHERE id = #{id}")
    Product findById(long id);

    /**
     * Returns all products.
     * @return the products
     */
    @Select("SELECT id, name, category, price, stock FROM products ORDER BY id")
    List<Product> findAll();

    /**
     * Returns products in one category.
     * @param category the category
     * @return the products
     */
    @Select("SELECT id, name, category, price, stock FROM products WHERE category = #{category} ORDER BY id")
    List<Product> findByCategory(String category);

    /**
     * Deletes a product by id.
     * @param id the product id
     * @return the affected row count
     */
    @Delete("DELETE FROM products WHERE id = #{id}")
    int deleteById(long id);
}
