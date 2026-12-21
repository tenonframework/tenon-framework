package com.example.data.service;

import com.example.data.mapper2.OrderMapper;
import com.example.data.model.Order;
import com.google.inject.Inject;
import org.tenonframework.aop.mark.Transactional;
import org.tenonframework.ioc.mark.Component;

import java.util.List;

/**
 * Service layer for the secondary datasource (db2). The injected {@link OrderMapper} is declared in
 * the mapper package bound to db2, so every call routes to that datasource's session automatically.
 *
 * @author Tang
 */
@Component
public class OrderService {

    @Inject
    private OrderMapper orderMapper;

    /**
     * Returns all orders.
     * @return the orders
     */
    public List<Order> findAll() {
        return orderMapper.findAll();
    }

    /**
     * Returns orders placed by one user.
     * @param userId the user id
     * @return the orders
     */
    public List<Order> findByUser(long userId) {
        return orderMapper.findByUser(userId);
    }

    /**
     * Saves an order in a transaction opened on db2.
     * @param order the order
     * @return the affected row count
     */
    @Transactional
    public int save(Order order) {
        return orderMapper.insert(order);
    }

    /**
     * Saves an order then forces a rollback to demonstrate transaction control on db2.
     * @param order the order
     * @return never returns normally
     */
    @Transactional
    public int saveAndRollback(Order order) {
        orderMapper.insert(order);
        throw new IllegalStateException("deliberate rollback on db2");
    }
}
