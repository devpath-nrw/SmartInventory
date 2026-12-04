package org.example;

import java.math.BigDecimal;
import java.util.Objects;

public record InventoryProduct(int id, String name, BigDecimal price, int quantity,
                               ProductCategory category, Integer minimumStock) {
    public InventoryProduct {
        Objects.requireNonNull(name);
        Objects.requireNonNull(price);
        category = category == null ? ProductCategory.OTHER : category;
        minimumStock = minimumStock == null ? 0 : minimumStock;
    }

    public InventoryProduct(int id, String name, BigDecimal price, int quantity) {
        this(id, name, price, quantity, ProductCategory.OTHER, 0);
    }

    StockStatus stockStatus() {
        return StockStatus.of(quantity, minimumStock);
    }
}
