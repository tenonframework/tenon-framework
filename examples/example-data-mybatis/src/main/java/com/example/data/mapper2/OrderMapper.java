package com.example.data.mapper2;

import com.example.data.model.Order;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * MyBatis mapper for orders, bound to the secondary datasource (db2) through the
 * {@code com.example.data.mapper2} mapper package configured for that datasource.
 *
 * <p>The SQL targets the {@code orders} table whose columns differ from the {@code users} table
 * in db1. The {@code user_id} column maps to {@link Order#getUserId()} because
 * {@code map-underscore-to-camel-case} is enabled for db2.</p>
 *
 * @author Tang
 */
public interface OrderMapper {

    /**
     * Inserts an order.
     * @param order the order
     * @return the affected row count
     */
    @Insert("INSERT INTO orders(id, user_id, amount, status) "
            + "VALUES(#{id}, #{userId}, #{amount}, #{status})")
    int insert(Order order);

    /**
     * Returns an order by id.
     * @param id the order id
     * @return the order
     */
    @Select("SELECT id, user_id, amount, status FROM orders WHERE id = #{id}")
    Order findById(long id);

    /**
     * Returns all orders.
     * @return the orders
     */
    @Select("SELECT id, user_id, amount, status FROM orders ORDER BY id")
    List<Order> findAll();

    /**
     * Returns orders placed by one user.
     * @param userId the user id
     * @return the orders
     */
    @Select("SELECT id, user_id, amount, status FROM orders WHERE user_id = #{userId} ORDER BY id")
    List<Order> findByUser(long userId);

    /**
     * Deletes an order by id.
     * @param id the order id
     * @return the affected row count
     */
    @Delete("DELETE FROM orders WHERE id = #{id}")
    int deleteById(long id);
}
