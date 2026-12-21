package com.example.data.service;

import com.example.data.mapper.UserMapper;
import com.example.data.mapper2.OrderMapper;
import com.example.data.mapper3.ProductMapper;
import com.example.data.model.Order;
import com.example.data.model.User;
import com.google.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.tenonframework.app.AppConfig;
import org.tenonframework.test.junit.TenonExtension;
import org.tenonframework.test.mark.Stub;
import org.tenonframework.test.mark.TenonTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Service-layer unit test using {@code @Stub} to replace MyBatis mappers with Mockito mocks.
 *
 * @author Tang
 */
@TenonTest(basePackages = "com.example.data.service", properties = {
        "app.name=data-test",
        "datasource.db1.maximum-pool-size=1"
})
@ExtendWith(TenonExtension.class)
class DataServiceStubTest {

    @Stub
    private UserMapper userMapper;

    @Stub
    private OrderMapper orderMapper;

    @Stub
    private ProductMapper productMapper;

    @Inject
    private UserService userService;

    @Inject
    private OrderService orderService;

    @Inject
    private AppConfig config;

    @Test
    void configurationOverridesAreApplied() {
        assertEquals("data-test", config.getName());
    }

    @Test
    void userServiceDelegatesToMapper() {
        User user = new User(1L, "Alice");
        when(userMapper.findAll()).thenReturn(List.of(user));

        List<User> users = userService.findAll();

        assertEquals(1, users.size());
        assertEquals("Alice", users.get(0).getName());
        verify(userMapper).findAll();
    }

    @Test
    void orderServiceDelegatesToSecondaryMapper() {
        Order order = new Order(10L, 1L, new BigDecimal("19.90"), "PAID");
        when(orderMapper.findByUser(1L)).thenReturn(List.of(order));

        List<Order> orders = orderService.findByUser(1L);

        assertEquals(1, orders.size());
        assertEquals("PAID", orders.get(0).getStatus());
        verify(orderMapper).findByUser(1L);
    }
}
