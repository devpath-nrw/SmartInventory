package org.example;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryMetricsTest {
    @Test
    void sumsExactPricesAndCountsAvailability() {
        var metrics = InventoryMetrics.from(List.of(product(1, "0.10", 3),
                product(2, "0.29", 2), product(3, "99.99", 0)));

        assertEquals(3, metrics.productCount());
        assertEquals(5, metrics.totalStock());
        assertEquals(new BigDecimal("0.88"), metrics.totalValue());
        assertEquals(2, metrics.inStockCount());
        assertEquals(1, metrics.outOfStockCount());
    }

    @Test
    void ranksDifferentMeasuresAndBreaksTiesById() {
        var metrics = InventoryMetrics.from(List.of(product(4, "2.50", 2),
                product(3, "1.00", 10), product(2, "5.00", 1),
                product(1, "99.99", 0), product(5, "0.00", 4)));

        assertEquals(List.of(3, 5, 4, 2), metrics.highestStock().stream().map(InventoryProduct::id).toList());
        assertEquals(List.of(3, 2, 4), metrics.highestValue().stream().map(InventoryProduct::id).toList());
    }

    @Test
    void limitsChartRowsButIncludesEveryProductInTotals() {
        var entries = java.util.stream.IntStream.rangeClosed(1, 8)
                .mapToObj(id -> product(id, "1.00", id)).toList();
        var metrics = InventoryMetrics.from(entries);

        assertEquals(8, metrics.productCount());
        assertEquals(36, metrics.totalStock());
        assertEquals(new BigDecimal("36.00"), metrics.totalValue());
        assertEquals(5, metrics.highestStock().size());
        assertEquals(5, metrics.highestValue().size());
    }

    @Test
    void canSumStockBeyondTheIntegerRangeAndRepresentEmptyInventory() {
        var large = InventoryMetrics.from(List.of(product(1, "1.00", Integer.MAX_VALUE), product(2, "1.00", 2)));
        assertEquals(2147483649L, large.totalStock());
        assertEquals(new BigDecimal("2147483649.00"), large.totalValue());

        var empty = InventoryMetrics.from(List.of());
        assertEquals(0, empty.productCount());
        assertEquals(BigDecimal.ZERO, empty.totalValue());
        assertTrue(empty.highestStock().isEmpty());
        assertTrue(empty.highestValue().isEmpty());
    }

    private InventoryProduct product(int id, String price, int stock) {
        return new InventoryProduct(id, "Produkt " + id, new BigDecimal(price), stock);
    }
}
