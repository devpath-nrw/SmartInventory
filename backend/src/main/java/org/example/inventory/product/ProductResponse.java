package org.example.inventory.product;

import java.math.BigDecimal;

public record ProductResponse(int id, String name, BigDecimal price, int quantity,
                              ProductCategory category, int minimumStock) {
    public ProductResponse(int id, String name, BigDecimal price, int quantity) {
        this(id, name, price, quantity, ProductCategory.OTHER, 0);
    }
}
