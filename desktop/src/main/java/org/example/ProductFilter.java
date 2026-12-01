package org.example;

import java.util.Locale;
import java.util.function.Predicate;

record ProductFilter(String query, ProductCategory category, StockStatus status) implements Predicate<InventoryProduct> {
    ProductFilter {
        query = query.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean test(InventoryProduct product) {
        return (product.name().toLowerCase(Locale.ROOT).contains(query)
                || Integer.toString(product.id()).contains(query))
                && (category == null || category == product.category())
                && (status == null || status == product.stockStatus());
    }

    boolean active() {
        return !query.isEmpty() || category != null || status != null;
    }
}
