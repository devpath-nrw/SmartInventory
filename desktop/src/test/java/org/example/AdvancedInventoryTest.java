package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdvancedInventoryTest {
    @ParameterizedTest
    @CsvSource({
            "0,0,OUT_OF_STOCK", "0,8,OUT_OF_STOCK", "1,0,AVAILABLE",
            "1,4,LOW_STOCK", "4,4,LOW_STOCK", "5,4,AVAILABLE"
    })
    void classifiesThresholdBoundaries(int quantity, int minimum, StockStatus expected) {
        assertEquals(expected, StockStatus.of(quantity, minimum));
    }

    @Test
    void filtersNameOrIdTogetherWithCategoryAndStatus() {
        var rows = List.of(product(51, "Drucksensor", 3, 3, ProductCategory.SENSORS),
                product(52, "Drucksensor", 5, 3, ProductCategory.SENSORS),
                product(53, "Sensorventil", 2, 3, ProductCategory.PNEUMATICS),
                product(54, "Drucksensor", 0, 3, ProductCategory.SENSORS));
        assertEquals(List.of(rows.getFirst()), rows.stream()
                .filter(new ProductFilter("  SENSOR ", ProductCategory.SENSORS, StockStatus.LOW_STOCK)).toList());
        assertEquals(List.of(rows.getLast()), rows.stream()
                .filter(new ProductFilter("54", null, StockStatus.OUT_OF_STOCK)).toList());
        var reset = new ProductFilter("", null, null);
        assertFalse(reset.active());
        assertEquals(rows, rows.stream().filter(reset).toList());
    }

    @Test
    void summarizesCategoryDistributionAndPrioritizesReplenishment() {
        var metrics = InventoryMetrics.from(List.of(
                product(5, "A", 5, 3, ProductCategory.SENSORS),
                product(4, "B", 4, 4, ProductCategory.SENSORS),
                product(3, "C", 1, 5, ProductCategory.PNEUMATICS),
                product(2, "D", 0, 0, ProductCategory.PNEUMATICS),
                product(1, "E", 0, Integer.MAX_VALUE, ProductCategory.OTHER)));
        assertEquals(1, metrics.availableCount());
        assertEquals(2, metrics.lowStockCount());
        assertEquals(2, metrics.outOfStockCount());
        assertEquals(2, metrics.categories().get(ProductCategory.SENSORS));
        assertEquals(2, metrics.categories().get(ProductCategory.PNEUMATICS));
        assertEquals(1, metrics.categories().get(ProductCategory.OTHER));
        assertEquals(List.of(1, 2, 3, 4), metrics.replenishment().stream().map(InventoryProduct::id).toList());
        assertEquals(2147483648L, InventoryMetrics.unitsToAvailable(metrics.replenishment().getFirst()));
        assertEquals(new BigDecimal("2.90"), metrics.totalValue());
    }

    @Test
    void parsesMetadataAndRejectsNegativeOrFractionalMinimumStock() {
        var valid = ProductFormValues.parse("5", "Prüfsensor", "68,40", "4", ProductCategory.SENSORS, " 4 ");
        assertEquals(ProductCategory.SENSORS, valid.category());
        assertEquals(4, valid.minimumStock());
        assertEquals(StockStatus.LOW_STOCK, valid.stockStatus());
        for (String invalid : List.of("-1", "0,5", "2147483648", "")) {
            assertThrows(IllegalArgumentException.class, () ->
                    ProductFormValues.parse("5", "Sensor", "68.40", "4", ProductCategory.SENSORS, invalid));
        }
    }

    private static InventoryProduct product(int id, String name, int quantity, int minimum, ProductCategory category) {
        return new InventoryProduct(id, name, new BigDecimal("0.29"), quantity, category, minimum);
    }
}
