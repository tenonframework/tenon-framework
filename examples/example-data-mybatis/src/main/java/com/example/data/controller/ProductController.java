package com.example.data.controller;

import com.example.data.model.Product;
import com.example.data.service.ProductService;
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
 * REST endpoints for products stored in the MySQL datasource (db3). These endpoints exercise a
 * schema that is independent from both db1's users and db2's orders.
 *
 * @author Tang
 */
@Controller
@Path("/data/products")
public class ProductController {

    @Inject
    private ProductService productService;

    /**
     * Lists all products from db3.
     * @return the products
     */
    @GET
    public Object list() {
        return productService.findAll();
    }

    /**
     * Lists products in one category from db3.
     * @param category the category
     * @return the products
     */
    @GET
    @Path("/category/{category}")
    public Object byCategory(@PathParam("category") String category) {
        return productService.findByCategory(category);
    }

    /**
     * Saves a product in db3 through a declarative transaction.
     * @param id the product id
     * @param name the product name
     * @param category the product category
     * @param price the product price
     * @param stock the stock quantity
     * @return the result
     */
    @POST
    @Path("/{id}/{name}/{category}/{price}/{stock}")
    public Object save(@PathParam("id") long id, @PathParam("name") String name,
                       @PathParam("category") String category, @PathParam("price") String price,
                       @PathParam("stock") int stock) {
        int rows = productService.save(new Product(id, name, category, new BigDecimal(price), stock));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datasource", "db3");
        result.put("inserted", rows);
        return result;
    }

    /**
     * Demonstrates a rolled-back insert on db3.
     * @param id the product id
     * @param name the product name
     * @param category the product category
     * @param price the product price
     * @param stock the stock quantity
     * @return the result
     */
    @POST
    @Path("/rollback/{id}/{name}/{category}/{price}/{stock}")
    public Object rollback(@PathParam("id") long id, @PathParam("name") String name,
                           @PathParam("category") String category, @PathParam("price") String price,
                           @PathParam("stock") int stock) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datasource", "db3");
        try {
            productService.saveAndRollback(
                    new Product(id, name, category, new BigDecimal(price), stock));
            result.put("rolledBack", false);
        } catch (IllegalStateException e) {
            result.put("rolledBack", true);
        }
        return result;
    }
}
