package com.example.bench.realworld.tenon.web;

import com.example.bench.realworld.tenon.model.OrderModels.BatchRequest;
import com.example.bench.realworld.tenon.model.OrderModels.BatchResponse;
import com.example.bench.realworld.tenon.model.OrderModels.OrderDTO;
import com.example.bench.realworld.tenon.service.OrderService;
import com.google.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.tenonframework.web.mark.Controller;

import java.util.List;

/**
 * Real-world benchmark HTTP endpoints.
 *
 * @author Tang
 */
@Controller
@Path("/api/orders")
public final class OrderController {

    private final OrderService service;

    /**
     * Creates the controller.
     * @param service the order service
     */
    @Inject
    public OrderController(OrderService service) {
        this.service = service;
    }

    /** Single order with 20 items (DB read, small JSON). */
    @GET
    @Path("/{id}")
    public OrderDTO byId(@PathParam("id") long id) {
        return service.findById(id);
    }

    /** Page of orders with items (DB read, large JSON). */
    @GET
    @Path("/page")
    public List<OrderDTO> page(@QueryParam("size") int size) {
        return service.findPage(size <= 0 ? 50 : size);
    }

    /** Single order plus one remote gRPC quote (DB + RPC). */
    @GET
    @Path("/quote")
    public OrderDTO quote(@QueryParam("id") int id) {
        return service.quote(id <= 0 ? 1 : id);
    }

    /** Page of orders plus several remote gRPC quotes (DB + RPC + large JSON). */
    @GET
    @Path("/mixed")
    public List<OrderDTO> mixed(@QueryParam("size") int size, @QueryParam("rpc") int rpc) {
        return service.mixed(size <= 0 ? 20 : size, rpc <= 0 ? 4 : rpc);
    }

    /** Large JSON request body plus transactional batch DB write. */
    @POST
    @Path("/batch")
    public BatchResponse batch(BatchRequest request) {
        return service.batch(request);
    }
}
