#!/usr/bin/env python3
"""Generate the deterministic large JSON batch payload used by both benchmark stacks."""
import json
import os
import sys

ORDER_COUNT = 50
ITEMS_PER_ORDER = 20


def build():
    orders = []
    for i in range(1, ORDER_COUNT + 1):
        oid = 1000 + i
        items = []
        amount = 0.0
        for j in range(ITEMS_PER_ORDER):
            sku = "SKU-%03d" % ((i + j) % 50 + 1)
            qty = 1 + ((i + j) % 5)
            unit_price = round(10.0 + ((i + j) % 90) + (j % 10) * 0.5, 2)
            amount += unit_price * qty
            items.append({
                "sku": sku,
                "qty": qty,
                "unitPrice": unit_price,
                "label": "line-%02d for order %04d, warehouse cn-east, category-%02d" % (j, oid, j % 8),
            })
        orders.append({
            "id": oid,
            "userId": (i % 200) + 1,
            "sku": "SKU-%03d" % (i % 50 + 1),
            "qty": 1 + (i % 12),
            "status": "PAID",
            "items": items,
        })
    return {"orders": orders}


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "payloads", "batch-orders.json")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        json.dump(build(), f, separators=(",", ":"))
    print("wrote %s (%d bytes)" % (out, os.path.getsize(out)))
