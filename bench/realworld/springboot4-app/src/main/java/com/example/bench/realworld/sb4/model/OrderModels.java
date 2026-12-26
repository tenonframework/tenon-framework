package com.example.bench.realworld.sb4.model;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.util.ArrayList;
import java.util.List;

/**
 * Data model shared by the Tenon real-world benchmark endpoints.
 *
 * @author Tang
 */
public final class OrderModels {

    private OrderModels() {
    }

    /** Joined order + item row returned by MyBatis. */
    public static final class OrderJoinRow {
        private long id;
        private long userId;
        private String sku;
        private int qty;
        private double amount;
        private String status;
        private String createdAt;
        private long itemId;
        private String itemSku;
        private int itemQty;
        private double unitPrice;
        private String label;

        public long getId() { return id; }
        public void setId(long id) { this.id = id; }
        public long getUserId() { return userId; }
        public void setUserId(long userId) { this.userId = userId; }
        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQty() { return qty; }
        public void setQty(int qty) { this.qty = qty; }
        public double getAmount() { return amount; }
        public void setAmount(double amount) { this.amount = amount; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
        public long getItemId() { return itemId; }
        public void setItemId(long itemId) { this.itemId = itemId; }
        public String getItemSku() { return itemSku; }
        public void setItemSku(String itemSku) { this.itemSku = itemSku; }
        public int getItemQty() { return itemQty; }
        public void setItemQty(int itemQty) { this.itemQty = itemQty; }
        public double getUnitPrice() { return unitPrice; }
        public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
    }

    /** Single line item in an order response. */
    @JsonPropertyOrder({"id","sku","qty","unitPrice","label"})
    public static final class ItemDTO {
        private long id;
        private String sku;
        private int qty;
        private double unitPrice;
        private String label;

        public long getId() { return id; }
        public void setId(long id) { this.id = id; }
        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQty() { return qty; }
        public void setQty(int qty) { this.qty = qty; }
        public double getUnitPrice() { return unitPrice; }
        public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
    }

    /** Remote pricing quote. */
    @JsonPropertyOrder({"sku","qty","unitPrice","discount","total","region"})
    public static final class QuoteDTO {
        private String sku;
        private int qty;
        private double unitPrice;
        private double discount;
        private double total;
        private String region;

        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQty() { return qty; }
        public void setQty(int qty) { this.qty = qty; }
        public double getUnitPrice() { return unitPrice; }
        public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }
        public double getDiscount() { return discount; }
        public void setDiscount(double discount) { this.discount = discount; }
        public double getTotal() { return total; }
        public void setTotal(double total) { this.total = total; }
        public String getRegion() { return region; }
        public void setRegion(String region) { this.region = region; }
    }

    /** API order representation. */
    @JsonPropertyOrder({"id","userId","sku","qty","amount","status","createdAt","items","quote"})
    public static final class OrderDTO {
        private long id;
        private long userId;
        private String sku;
        private int qty;
        private double amount;
        private String status;
        private String createdAt;
        private List<ItemDTO> items = new ArrayList<>();
        private QuoteDTO quote;

        public long getId() { return id; }
        public void setId(long id) { this.id = id; }
        public long getUserId() { return userId; }
        public void setUserId(long userId) { this.userId = userId; }
        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQty() { return qty; }
        public void setQty(int qty) { this.qty = qty; }
        public double getAmount() { return amount; }
        public void setAmount(double amount) { this.amount = amount; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
        public List<ItemDTO> getItems() { return items; }
        public void setItems(List<ItemDTO> items) { this.items = items; }
        public QuoteDTO getQuote() { return quote; }
        public void setQuote(QuoteDTO quote) { this.quote = quote; }
    }

    /** Incoming batch item. */
    public static final class BatchItem {
        private String sku;
        private int qty;
        private double unitPrice;
        private String label;

        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQty() { return qty; }
        public void setQty(int qty) { this.qty = qty; }
        public double getUnitPrice() { return unitPrice; }
        public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
    }

    /** Incoming batch order. */
    public static final class BatchOrder {
        private long id;
        private long userId;
        private String sku;
        private int qty;
        private String status;
        private String createdAt;
        private double amount;
        private List<BatchItem> items = new ArrayList<>();

        public long getId() { return id; }
        public void setId(long id) { this.id = id; }
        public long getUserId() { return userId; }
        public void setUserId(long userId) { this.userId = userId; }
        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQty() { return qty; }
        public void setQty(int qty) { this.qty = qty; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
        public double getAmount() { return amount; }
        public void setAmount(double amount) { this.amount = amount; }
        public List<BatchItem> getItems() { return items; }
        public void setItems(List<BatchItem> items) { this.items = items; }
    }

    /** Incoming batch envelope. */
    public static final class BatchRequest {
        private List<BatchOrder> orders = new ArrayList<>();

        public List<BatchOrder> getOrders() { return orders; }
        public void setOrders(List<BatchOrder> orders) { this.orders = orders; }
    }

    /** Stored item row for batch insert. */
    public static final class StoredItem {
        private long id;
        private long orderId;
        private String sku;
        private int qty;
        private double unitPrice;
        private String label;

        public long getId() { return id; }
        public void setId(long id) { this.id = id; }
        public long getOrderId() { return orderId; }
        public void setOrderId(long orderId) { this.orderId = orderId; }
        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQty() { return qty; }
        public void setQty(int qty) { this.qty = qty; }
        public double getUnitPrice() { return unitPrice; }
        public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
    }

    /** Batch write summary. */
    @JsonPropertyOrder({"orders","items","totalAmount"})
    public static final class BatchResponse {
        private int orders;
        private int items;
        private double totalAmount;

        public int getOrders() { return orders; }
        public void setOrders(int orders) { this.orders = orders; }
        public int getItems() { return items; }
        public void setItems(int items) { this.items = items; }
        public double getTotalAmount() { return totalAmount; }
        public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }
    }
}
