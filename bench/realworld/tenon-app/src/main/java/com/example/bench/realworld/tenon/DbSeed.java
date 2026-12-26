package com.example.bench.realworld.tenon;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * Deterministic H2 seed data shared by both benchmark stacks (identical rows).
 *
 * @author Tang
 */
public final class DbSeed {

    /** Shared in-memory database name. */
    public static final String URL = "jdbc:h2:mem:realworld;DB_CLOSE_DELAY=-1";

    /** Number of seeded orders. */
    public static final int ORDER_COUNT = 1000;

    /** Number of line items per order. */
    public static final int ITEMS_PER_ORDER = 20;

    private DbSeed() {
    }

    /**
     * Creates the schema and seeds 1000 orders with 20 items each when empty.
     * @throws Exception on database error
     */
    public static void init() throws Exception {
        Class.forName("org.h2.Driver");
        try (Connection c = DriverManager.getConnection(URL, "sa", "");
             Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS orders ("
                    + "id BIGINT PRIMARY KEY, user_id BIGINT, sku VARCHAR(32), qty INT, "
                    + "amount DECIMAL(12,2), status VARCHAR(20), created_at VARCHAR(32))");
            st.execute("CREATE TABLE IF NOT EXISTS order_items ("
                    + "id BIGINT PRIMARY KEY, order_id BIGINT, sku VARCHAR(32), qty INT, "
                    + "unit_price DECIMAL(10,2), label VARCHAR(160))");
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM orders")) {
                if (rs.next() && rs.getLong(1) > 0) {
                    return;
                }
            }
            c.setAutoCommit(false);
            try (PreparedStatement orders = c.prepareStatement(
                    "INSERT INTO orders (id, user_id, sku, qty, amount, status, created_at) "
                            + "VALUES (?,?,?,?,?,?,?)");
                 PreparedStatement items = c.prepareStatement(
                    "INSERT INTO order_items (id, order_id, sku, qty, unit_price, label) "
                            + "VALUES (?,?,?,?,?,?)")) {
                for (int i = 1; i <= ORDER_COUNT; i++) {
                    String sku = String.format("SKU-%03d", (i % 50) + 1);
                    int qty = 1 + (i % 12);
                    double amount = 0.0;
                    for (int j = 0; j < ITEMS_PER_ORDER; j++) {
                        String itemSku = String.format("SKU-%03d", ((i + j) % 50) + 1);
                        int itemQty = 1 + ((i + j) % 5);
                        double unitPrice = 10.0 + ((i + j) % 90) + (j % 10) * 0.5;
                        amount += unitPrice * itemQty;
                        items.setLong(1, (long) i * 100 + j);
                        items.setLong(2, i);
                        items.setString(3, itemSku);
                        items.setInt(4, itemQty);
                        items.setDouble(5, unitPrice);
                        items.setString(6, String.format(
                                "line-%02d for order %04d, warehouse cn-east, category-%02d",
                                j, i, j % 8));
                        items.addBatch();
                    }
                    orders.setLong(1, i);
                    orders.setLong(2, (i % 200) + 1);
                    orders.setString(3, sku);
                    orders.setInt(4, qty);
                    orders.setDouble(5, Math.round(amount * 100.0) / 100.0);
                    orders.setString(6, "PAID");
                    orders.setString(7, "2026-12-01 10:00:00");
                    orders.addBatch();
                    if (i % 100 == 0) {
                        orders.executeBatch();
                        items.executeBatch();
                    }
                }
                orders.executeBatch();
                items.executeBatch();
            }
            c.commit();
        }
    }
}
