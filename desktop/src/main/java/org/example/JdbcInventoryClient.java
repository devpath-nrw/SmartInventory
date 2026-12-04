package org.example;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CompletableFuture;

final class JdbcInventoryClient implements InventoryClient {
    private final ProductRepository repository = new ProductRepository();

    @Override
    public CompletableFuture<List<InventoryProduct>> list() {
        return execute(repository::listInventory);
    }

    @Override
    public CompletableFuture<InventoryProduct> get(int id) {
        return list().thenApply(products -> products.stream().filter(product -> product.id() == id)
                .findFirst().orElseThrow(() -> InventoryRequestException.forStatus(404)));
    }

    @Override
    public CompletableFuture<InventoryProduct> create(InventoryProduct product) {
        return execute(() -> {
            repository.addInventory(product);
            return product;
        });
    }

    @Override
    public CompletableFuture<InventoryProduct> update(InventoryProduct product) {
        return execute(() -> {
            requireExisting(repository.updateInventory(product));
            return product;
        });
    }

    @Override
    public CompletableFuture<Void> delete(int id) {
        return execute(() -> {
            requireExisting(repository.deleteProduct(id));
            return null;
        });
    }

    private void requireExisting(boolean changed) {
        if (!changed) {
            throw InventoryRequestException.forStatus(404);
        }
    }

    private <T> CompletableFuture<T> execute(SqlOperation<T> operation) {
        CompletableFuture<T> result = new CompletableFuture<>();
        Thread.startVirtualThread(() -> {
            try {
                result.complete(operation.run());
            } catch (SQLException exception) {
                result.completeExceptionally(switch (String.valueOf(exception.getSQLState())) {
                    case "23505" -> InventoryRequestException.forStatus(409);
                    case "0A000" -> new InventoryRequestException(0,
                            "Kategorie und Mindestbestand benötigen ein aktualisiertes Datenbankschema.");
                    default -> new InventoryRequestException(0, "Die Datenbankanfrage ist fehlgeschlagen.");
                });
            } catch (RuntimeException exception) {
                result.completeExceptionally(exception);
            }
        });
        return result;
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T run() throws SQLException;
    }
}
