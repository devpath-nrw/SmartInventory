package org.example;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ProductRepository {
    private static final String PRODUCTS = "public.products";
    private final ConnectionSource connections;

    public ProductRepository() {
        this(DatabaseConnection::getConnection);
    }

    ProductRepository(ConnectionSource connections) {
        this.connections = connections;
    }

    public void addProduct(Product product) throws SQLException {
        addInventory(toInventory(product));
    }

    public List<Product> getAllProducts() throws SQLException {
        return listInventory().stream().map(product -> new Product(product.id(), product.name(),
                product.price().doubleValue(), product.quantity())).toList();
    }

    public boolean updateProduct(Product product) throws SQLException {
        return updateInventory(toInventory(product), false);
    }

    public boolean deleteProduct(int id) throws SQLException {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM " + PRODUCTS + " WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        }
    }

    List<InventoryProduct> listInventory() throws SQLException {
        List<InventoryProduct> products = new ArrayList<>();
        try (Connection connection = connections.open()) {
            boolean extended = supportsMetadata(connection);
            String columns = extended ? "id, name, price, quantity, category, minimum_stock" : "id, name, price, quantity";
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + columns + " FROM " + PRODUCTS + " ORDER BY id");
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    products.add(new InventoryProduct(rows.getInt("id"), rows.getString("name"),
                            rows.getBigDecimal("price"), rows.getInt("quantity"),
                            extended ? ProductCategory.valueOf(rows.getString("category")) : ProductCategory.OTHER,
                            extended ? rows.getInt("minimum_stock") : 0));
                }
            }
        }
        return products;
    }

    void addInventory(InventoryProduct product) throws SQLException {
        try (Connection connection = connections.open()) {
            boolean extended = supportsMetadata(connection);
            validateMetadata(product, extended);
            String sql = extended
                    ? "INSERT INTO " + PRODUCTS + " (name, price, quantity, category, minimum_stock, id) VALUES (?, ?, ?, ?, ?, ?)"
                    : "INSERT INTO " + PRODUCTS + " (name, price, quantity, id) VALUES (?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindProduct(statement, product, extended);
                statement.executeUpdate();
            }
        }
    }

    boolean updateInventory(InventoryProduct product) throws SQLException {
        return updateInventory(product, true);
    }

    private boolean updateInventory(InventoryProduct product, boolean editMetadata) throws SQLException {
        try (Connection connection = connections.open()) {
            boolean extended = editMetadata && supportsMetadata(connection);
            validateMetadata(product, extended);
            String sql = "UPDATE " + PRODUCTS + " SET name = ?, price = ?, quantity = ?"
                    + (extended ? ", category = ?, minimum_stock = ?" : "") + " WHERE id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindProduct(statement, product, extended);
                return statement.executeUpdate() > 0;
            }
        }
    }

    private static boolean supportsMetadata(Connection connection) throws SQLException {
        try (ResultSet columns = connection.getMetaData().getColumns(null, "public", "products", null)) {
            boolean category = false;
            boolean minimumStock = false;
            while (columns.next()) {
                String name = columns.getString("COLUMN_NAME");
                category |= "category".equals(name);
                minimumStock |= "minimum_stock".equals(name);
            }
            return category && minimumStock;
        }
    }

    private static void validateMetadata(InventoryProduct product, boolean extended) throws SQLException {
        if (!extended && (product.category() != ProductCategory.OTHER || product.minimumStock() != 0)) {
            throw new SQLException("Kategorie und Mindestbestand benötigen ein aktualisiertes Datenbankschema.", "0A000");
        }
    }

    private static void bindProduct(PreparedStatement statement, InventoryProduct product, boolean extended)
            throws SQLException {
        statement.setString(1, product.name());
        statement.setBigDecimal(2, product.price());
        statement.setInt(3, product.quantity());
        if (extended) {
            statement.setString(4, product.category().name());
            statement.setInt(5, product.minimumStock());
        }
        statement.setInt(extended ? 6 : 4, product.id());
    }

    private static InventoryProduct toInventory(Product product) {
        return new InventoryProduct(product.getId(), product.getName(),
                BigDecimal.valueOf(product.getPrice()), product.getQuantity());
    }

    @FunctionalInterface
    interface ConnectionSource {
        Connection open() throws SQLException;
    }
}
