package com.example.bench.realworld.sb4.web;

import com.example.bench.realworld.sb4.model.OrderModels.BatchRequest;
import com.example.bench.realworld.sb4.model.OrderModels.BatchResponse;
import com.example.bench.realworld.sb4.model.OrderModels.OrderDTO;
import com.example.bench.realworld.sb4.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Real-world benchmark HTTP endpoints.
 *
 * @author Tang
 */
@RestController
@RequestMapping("/api/orders")
public final class OrderController {

    private final OrderService service;

    /**
     * Creates the controller.
     * @param service the order service
     */
    public OrderController(OrderService service) {
        this.service = service;
    }

    /** Single order with 20 items (DB read, small JSON). */
    @GetMapping("/{id}")
    public OrderDTO byId(@PathVariable("id") long id) {
        return service.findById(id);
    }

    /** Page of orders with items (DB read, large JSON). */
    @GetMapping("/page")
    public List<OrderDTO> page(@RequestParam(value = "size", defaultValue = "50") int size) {
        return service.findPage(size <= 0 ? 50 : size);
    }

    /** Single order plus one remote gRPC quote (DB + RPC). */
    @GetMapping("/quote")
    public OrderDTO quote(@RequestParam(value = "id", defaultValue = "1") int id) {
        return service.quote(id <= 0 ? 1 : id);
    }

    /** Page of orders plus several remote gRPC quotes (DB + RPC + large JSON). */
    @GetMapping("/mixed")
    public List<OrderDTO> mixed(@RequestParam(value = "size", defaultValue = "20") int size,
                                @RequestParam(value = "rpc", defaultValue = "4") int rpc) {
        return service.mixed(size <= 0 ? 20 : size, rpc <= 0 ? 4 : rpc);
    }

    /** Large JSON request body plus transactional batch DB write. */
    @PostMapping("/batch")
    public BatchResponse batch(@RequestBody BatchRequest request) {
        return service.batch(request);
    }
}
