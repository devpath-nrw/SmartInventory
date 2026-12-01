package org.example;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

record InventoryMetrics(int productCount, long totalStock, BigDecimal totalValue, int inStockCount,
                        List<InventoryProduct> highestStock, List<InventoryProduct> highestValue,
                        int lowStockCount, Map<ProductCategory, Integer> categories,
                        List<InventoryProduct> replenishment) {
    private static final int CHART_LIMIT = 5;

    static InventoryMetrics from(List<InventoryProduct> products) {
        long stock = 0;
        BigDecimal value = BigDecimal.ZERO;
        int inStock = 0;
        int low = 0;
        var categories = new EnumMap<ProductCategory, Integer>(ProductCategory.class);
        for (InventoryProduct product : products) {
            stock += product.quantity();
            value = value.add(stockValue(product));
            if (product.quantity() > 0) {
                inStock++;
            }
            if (product.stockStatus() == StockStatus.LOW_STOCK) {
                low++;
            }
            categories.merge(product.category(), 1, Integer::sum);
        }

        var highestStock = products.stream()
                .filter(product -> product.quantity() > 0)
                .sorted(Comparator.comparingInt(InventoryProduct::quantity).reversed()
                        .thenComparingInt(InventoryProduct::id))
                .limit(CHART_LIMIT).toList();
        var highestValue = products.stream()
                .filter(product -> stockValue(product).signum() > 0)
                .sorted(Comparator.comparing(InventoryMetrics::stockValue).reversed()
                        .thenComparingInt(InventoryProduct::id))
                .limit(CHART_LIMIT).toList();
        var alerts = products.stream().filter(product -> product.stockStatus() != StockStatus.AVAILABLE)
                .sorted(Comparator.comparing(InventoryProduct::stockStatus).reversed()
                        .thenComparing(Comparator.comparingLong(InventoryMetrics::unitsToAvailable).reversed())
                        .thenComparingInt(InventoryProduct::id))
                .toList();
        return new InventoryMetrics(products.size(), stock, value, inStock, highestStock, highestValue,
                low, Map.copyOf(categories), alerts);
    }

    static BigDecimal stockValue(InventoryProduct product) {
        return product.price().multiply(BigDecimal.valueOf(product.quantity()));
    }

    int outOfStockCount() {
        return productCount - inStockCount;
    }

    int availableCount() {
        return inStockCount - lowStockCount;
    }

    static long unitsToAvailable(InventoryProduct product) {
        return Math.max(0, (long) product.minimumStock() + 1 - product.quantity());
    }
}
