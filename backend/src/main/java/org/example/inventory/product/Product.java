package org.example.inventory.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "products", schema = "public")
public class Product {
    @Id
    private Integer id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ProductCategory category = ProductCategory.OTHER;

    @Column(name = "minimum_stock", nullable = false)
    private int minimumStock;

    protected Product() {
    }

    Product(int id, String name, BigDecimal price, int quantity) {
        this(id, name, price, quantity, null, null);
    }

    Product(int id, String name, BigDecimal price, int quantity, ProductCategory category, Integer minimumStock) {
        this.id = id;
        update(name, price, quantity, category, minimumStock);
    }

    void update(String name, BigDecimal price, int quantity, ProductCategory category, Integer minimumStock) {
        this.name = name;
        this.price = price;
        this.quantity = quantity;
        if (category != null) {
            this.category = category;
        }
        if (minimumStock != null) {
            this.minimumStock = minimumStock;
        }
    }

    ProductResponse toResponse() {
        return new ProductResponse(id, name, price, quantity, category, minimumStock);
    }
}
