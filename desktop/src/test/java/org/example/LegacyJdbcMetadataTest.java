package org.example;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LegacyJdbcMetadataTest {
    @Test
    void continuesToReadAndWriteV1AndRejectsUnsupportedMetadata() throws Exception {
        String url = url();
        try (var database = DriverManager.getConnection(url)) {
            var repository = repository(url);
            createLegacyTable(database);
            repository.addInventory(new InventoryProduct(1, "Sensor", new BigDecimal("0.29"), 5));
            assertTrue(repository.updateInventory(new InventoryProduct(1, "Sensor", new BigDecimal("0.10"), 3)));
            assertEquals(new InventoryProduct(1, "Sensor", new BigDecimal("0.10"), 3), repository.listInventory().getFirst());
            var failure = assertThrows(SQLException.class, () ->
                    repository.addInventory(new InventoryProduct(2, "Pumpe", new BigDecimal("1.30"), 4, ProductCategory.PNEUMATICS, 2)));
            assertEquals("0A000", failure.getSQLState());
            assertEquals(1, repository.listInventory().size());
            assertTrue(repository.deleteProduct(1));
        }
    }

    @Test
    void writesExactCentsAndDoesNotEraseNewFieldsOnLegacyUpdates() throws Exception {
        String url = url();
        try (var database = DriverManager.getConnection(url)) {
            var repository = repository(url);
            createLegacyTable(database);
            try (var sql = database.createStatement()) {
                sql.execute("ALTER TABLE public.products ADD category VARCHAR(32) NOT NULL DEFAULT 'OTHER'");
                sql.execute("ALTER TABLE public.products ADD minimum_stock INTEGER NOT NULL DEFAULT 0");
            }
            repository.addInventory(new InventoryProduct(1, "Sensor", new BigDecimal("0.29"), 5, ProductCategory.SENSORS, 4));
            assertTrue(repository.updateProduct(new Product(1, "Prüfsensor", 99999999.99, 3)));
            assertEquals(new InventoryProduct(1, "Prüfsensor", new BigDecimal("99999999.99"), 3, ProductCategory.SENSORS, 4),
                    repository.listInventory().getFirst());
            assertTrue(repository.updateInventory(new InventoryProduct(1, "Prüfsensor", new BigDecimal("0.10"), 3,
                    ProductCategory.ELECTRICAL_COMPONENTS, 0)));
            assertEquals(ProductCategory.ELECTRICAL_COMPONENTS, repository.listInventory().getFirst().category());
        }
    }

    private static String url() {
        return "jdbc:h2:mem:legacy-" + UUID.randomUUID() + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE";
    }

    private static ProductRepository repository(String url) {
        return new ProductRepository(() -> DriverManager.getConnection(url));
    }

    private static void createLegacyTable(java.sql.Connection database) throws SQLException {
        try (var sql = database.createStatement()) {
            sql.execute("""
                    CREATE TABLE public.products (id INTEGER PRIMARY KEY, name VARCHAR(100) NOT NULL,
                        price NUMERIC(10,2) NOT NULL, quantity INTEGER NOT NULL)
                    """);
        }
    }
}
