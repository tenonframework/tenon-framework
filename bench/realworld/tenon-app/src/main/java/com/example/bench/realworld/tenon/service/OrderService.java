package com.example.bench.realworld.tenon.service;

import com.example.bench.realworld.pricing.PricingServiceGrpc;
import com.example.bench.realworld.pricing.QuoteRequest;
import com.example.bench.realworld.pricing.QuoteResponse;
import com.example.bench.realworld.tenon.mapper.BenchMapper;
import com.example.bench.realworld.tenon.model.OrderModels.BatchItem;
import com.example.bench.realworld.tenon.model.OrderModels.BatchOrder;
import com.example.bench.realworld.tenon.model.OrderModels.BatchRequest;
import com.example.bench.realworld.tenon.model.OrderModels.BatchResponse;
import com.example.bench.realworld.tenon.model.OrderModels.ItemDTO;
import com.example.bench.realworld.tenon.model.OrderModels.OrderDTO;
import com.example.bench.realworld.tenon.model.OrderModels.OrderJoinRow;
import com.example.bench.realworld.tenon.model.OrderModels.QuoteDTO;
import com.example.bench.realworld.tenon.model.OrderModels.StoredItem;
import com.google.inject.Inject;
import org.tenonframework.aop.mark.Transactional;
import org.tenonframework.ioc.mark.Component;
import org.tenonframework.rpc.grpc.transport.GrpcTransport;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Real-world order service: MyBatis/H2 reads and writes plus a remote gRPC pricing call.
 *
 * @author Tang
 */
@Component
public class OrderService {

    private static final String PRICING_SERVICE = "bench.pricing.PricingService";

    private static final AtomicLong ORDER_ID_SEQ = new AtomicLong(100000);

    private final BenchMapper mapper;
    private final PricingServiceGrpc.PricingServiceBlockingStub pricingStub;

    /**
     * Creates the service with the injected mapper and gRPC transport.
     * @param mapper the MyBatis mapper
     * @param transport the Tenon gRPC transport (provides context propagation and channel reuse)
     */
    @Inject
    public OrderService(BenchMapper mapper, GrpcTransport transport) {
        this.mapper = mapper;
        this.pricingStub = transport.stub(PRICING_SERVICE, PricingServiceGrpc::newBlockingStub);
    }

    /**
     * Reads one order with its items.
     * @param id the order id
     * @return the order, or {@code null} when not found
     */
    public OrderDTO findById(long id) {
        return assemble(mapper.findJoinById(id)).stream().findFirst().orElse(null);
    }

    /**
     * Reads a page of orders with all their items.
     * @param size the number of orders (1..50)
     * @return the assembled orders
     */
    public List<OrderDTO> findPage(int size) {
        int limit = Math.max(1, Math.min(50, size));
        return assemble(mapper.findJoinRange(1, limit));
    }

    /**
     * Reads one order and enriches it with a remote pricing quote.
     * @param id the order id
     * @return the enriched order
     */
    public OrderDTO quote(long id) {
        OrderDTO order = findById(id);
        if (order != null) {
            order.setQuote(fetchQuote(order));
        }
        return order;
    }

    /**
     * Reads a page of orders and performs a bounded number of remote pricing calls.
     * @param size the number of orders (1..20)
     * @param rpcCalls the number of remote quotes to attach (1..20)
     * @return the assembled orders
     */
    public List<OrderDTO> mixed(int size, int rpcCalls) {
        int limit = Math.max(1, Math.min(20, size));
        List<OrderDTO> orders = assemble(mapper.findJoinRange(1, limit));
        int calls = Math.max(0, Math.min(rpcCalls, orders.size()));
        for (int i = 0; i < calls; i++) {
            orders.get(i).setQuote(fetchQuote(orders.get(i)));
        }
        return orders;
    }

    /**
     * Writes a batch of orders and their items in one transaction.
     * @param request the batch request
     * @return the write summary
     */
    @Transactional
    public BatchResponse batch(BatchRequest request) {
        List<BatchOrder> orders = request.getOrders();
        double totalAmount = 0.0;
        int itemCount = 0;
        List<StoredItem> items = new ArrayList<>();
        for (BatchOrder order : orders) {
            long orderId = ORDER_ID_SEQ.incrementAndGet();
            order.setId(orderId);
            double amount = 0.0;
            int idx = 0;
            for (BatchItem item : order.getItems()) {
                StoredItem stored = new StoredItem();
                stored.setId(orderId * 100 + idx++);
                stored.setOrderId(orderId);
                stored.setSku(item.getSku());
                stored.setQty(item.getQty());
                stored.setUnitPrice(item.getUnitPrice());
                stored.setLabel(item.getLabel());
                items.add(stored);
                amount += item.getUnitPrice() * item.getQty();
            }
            order.setAmount(Math.round(amount * 100.0) / 100.0);
            totalAmount += order.getAmount();
            itemCount += order.getItems().size();
        }
        mapper.insertOrders(orders);
        mapper.insertItems(items);
        BatchResponse response = new BatchResponse();
        response.setOrders(orders.size());
        response.setItems(itemCount);
        response.setTotalAmount(Math.round(totalAmount * 100.0) / 100.0);
        return response;
    }

    private QuoteDTO fetchQuote(OrderDTO order) {
        QuoteResponse reply = pricingStub.withDeadlineAfter(3000, TimeUnit.MILLISECONDS)
                .quote(QuoteRequest.newBuilder()
                        .setSku(order.getSku())
                        .setQty(order.getQty())
                        .setOrderId(order.getId())
                        .build());
        QuoteDTO quote = new QuoteDTO();
        quote.setSku(reply.getSku());
        quote.setQty(reply.getQty());
        quote.setUnitPrice(reply.getUnitPrice());
        quote.setDiscount(reply.getDiscount());
        quote.setTotal(reply.getTotal());
        quote.setRegion(reply.getRegion());
        return quote;
    }

    private static List<OrderDTO> assemble(List<OrderJoinRow> rows) {
        Map<Long, OrderDTO> byId = new LinkedHashMap<>();
        for (OrderJoinRow row : rows) {
            OrderDTO order = byId.get(row.getId());
            if (order == null) {
                order = new OrderDTO();
                order.setId(row.getId());
                order.setUserId(row.getUserId());
                order.setSku(row.getSku());
                order.setQty(row.getQty());
                order.setAmount(row.getAmount());
                order.setStatus(row.getStatus());
                order.setCreatedAt(row.getCreatedAt());
                byId.put(row.getId(), order);
            }
            ItemDTO item = new ItemDTO();
            item.setId(row.getItemId());
            item.setSku(row.getItemSku());
            item.setQty(row.getItemQty());
            item.setUnitPrice(row.getUnitPrice());
            item.setLabel(row.getLabel());
            order.getItems().add(item);
        }
        return new ArrayList<>(byId.values());
    }
}
