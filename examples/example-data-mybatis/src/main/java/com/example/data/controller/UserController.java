package com.example.data.controller;

import com.example.data.model.User;
import com.example.data.service.UserService;
import com.google.inject.Inject;
import org.tenonframework.data.mybatis.ds.DataSourceRegistry;
import org.tenonframework.data.mybatis.session.SqlSessionFactoryRegistry;
import org.tenonframework.web.mark.Controller;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST endpoints for users stored in the primary datasource (db1).
 *
 * @author Tang
 */
@Controller
@Path("/data/users")
public class UserController {

    @Inject
    private UserService userService;

    @Inject
    private DataSourceRegistry dataSourceRegistry;

    @Inject
    private SqlSessionFactoryRegistry sqlSessionFactoryRegistry;

    /**
     * Lists registered datasources and factories.
     * @return the registry summary
     */
    @GET
    @Path("/sources")
    public Object sources() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("primary", dataSourceRegistry.primaryName());
        result.put("datasources", new ArrayList<>(dataSourceRegistry.all().keySet()));
        result.put("factories", new ArrayList<>(sqlSessionFactoryRegistry.all().keySet()));
        return result;
    }

    /**
     * Lists users from the primary datasource.
     * @return the users
     */
    @GET
    public Object list() {
        return userService.findAll();
    }

    /**
     * Saves a user from query parameters.
     * @param id the id
     * @param name the name
     * @return the result
     */
    @POST
    @Path("/{id}/{name}")
    public Object save(@PathParam("id") long id, @PathParam("name") String name) {
        int rows = userService.save(new User(id, name));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datasource", "db1");
        result.put("inserted", rows);
        return result;
    }

    /**
     * Demonstrates a rolled-back insert.
     * @param id the id
     * @param name the name
     * @return the result
     */
    @POST
    @Path("/rollback/{id}/{name}")
    public Object rollback(@PathParam("id") long id, @PathParam("name") String name) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            userService.saveAndRollback(new User(id, name));
            result.put("rolledBack", false);
        } catch (IllegalStateException e) {
            result.put("rolledBack", true);
        }
        return result;
    }
}
