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
 * <p>This mapper intentionally mixes both SQL styles in one interface: {@code insert},
 * {@code findById}, {@code findAll} and {@code deleteById} use annotations, while
 * {@code findByUser} is declared in {@code classpath:mapper/db2/OrderMapper.xml} and loaded
 * through the db2 {@code mapper-locations} setting. The framework registers mapper interfaces
 * first (annotation statements) and then loads XML, so the two styles coexist as long as no
 * method is defined twice. Defining the same id in both places would leave the annotation in
 * effect and silently discard the XML statement.</p>
 *
 * <p>The SQL targets the {@code orders} table whose columns differ from the {@code users} table
 * in db1. The XML statement uses an explicit {@code resultMap} to map {@code user_id} to
 * {@link Order#getUserId()}.</p>
 *
 * @author Tang
 */
public interface OrderMapper {

    /**
     * Inserts an order. Annotation SQL.
     * @param order the order
     * @return the affected row count
     */
    @Insert("INSERT INTO orders(id, user_id, amount, status) "
            + "VALUES(#{id}, #{userId}, #{amount}, #{status})")
    int insert(Order order);

    /**
     * Returns an order by id. Annotation SQL.
     * @param id the order id
     * @return the order
     */
    @Select("SELECT id, user_id, amount, status FROM orders WHERE id = #{id}")
    Order findById(long id);

    /**
     * Returns all orders. Annotation SQL.
     * @return the orders
     */
    @Select("SELECT id, user_id, amount, status FROM orders ORDER BY id")
    List<Order> findAll();

    /**
     * Returns orders placed by one user. XML SQL from {@code mapper/db2/OrderMapper.xml}.
     * @param userId the user id
     * @return the orders
     */
    List<Order> findByUser(long userId);

    /**
     * Deletes an order by id. Annotation SQL.
     * @param id the order id
     * @return the affected row count
     */
    @Delete("DELETE FROM orders WHERE id = #{id}")
    int deleteById(long id);
}
