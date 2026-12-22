package com.example.data.controller;

import com.example.data.model.Order;
import com.example.data.service.OrderService;
import com.google.inject.Inject;
import org.tenonframework.web.mark.Controller;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST endpoints for orders stored in the secondary datasource (db2). These endpoints exercise a
 * schema that is independent from the users schema in the primary datasource.
 *
 * @author Tang
 */
@Controller
@Path("/data/orders")
public class OrderController {

    @Inject
    private OrderService orderService;

    /**
     * Lists all orders from db2.
     * @return the orders
     */
    @GET
    public Object list() {
        return orderService.findAll();
    }

    /**
     * Lists orders placed by one user from db2.
     * @param userId the user id
     * @return the orders
     */
    @GET
    @Path("/user/{userId}")
    public Object byUser(@PathParam("userId") long userId) {
        return orderService.findByUser(userId);
    }

    /**
     * Saves an order in db2 through a declarative transaction.
     * @param id the order id
     * @param userId the user id
     * @param amount the order amount
     * @param status the order status
     * @return the result
     */
    @POST
    @Path("/{id}/{userId}/{amount}/{status}")
    public Object save(@PathParam("id") long id, @PathParam("userId") long userId,
                       @PathParam("amount") String amount, @PathParam("status") String status) {
        int rows = orderService.save(new Order(id, userId, new BigDecimal(amount), status));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datasource", "db2");
        result.put("inserted", rows);
        return result;
    }

    /**
     * Demonstrates a rolled-back insert on db2.
     * @param id the order id
     * @param userId the user id
     * @param amount the order amount
     * @param status the order status
     * @return the result
     */
    @POST
    @Path("/rollback/{id}/{userId}/{amount}/{status}")
    public Object rollback(@PathParam("id") long id, @PathParam("userId") long userId,
                           @PathParam("amount") String amount, @PathParam("status") String status) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datasource", "db2");
        try {
            orderService.saveAndRollback(new Order(id, userId, new BigDecimal(amount), status));
            result.put("rolledBack", false);
        } catch (IllegalStateException e) {
            result.put("rolledBack", true);
        }
        return result;
    }
}
