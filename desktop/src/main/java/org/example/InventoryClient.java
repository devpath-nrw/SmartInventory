package org.example;

import java.util.List;
import java.util.concurrent.CompletableFuture;

interface InventoryClient {
    static InventoryClient configured() {
        if ("jdbc".equalsIgnoreCase(System.getenv("INVENTORY_TRANSPORT"))) {
            return new JdbcInventoryClient();
        }
        String url = System.getProperty("inventory.api.base-url",
                System.getenv().getOrDefault("INVENTORY_API_BASE_URL", "http://localhost:8080"));
        return new ProductApiClient(url);
    }

    CompletableFuture<List<InventoryProduct>> list();

    CompletableFuture<InventoryProduct> get(int id);

    CompletableFuture<InventoryProduct> create(InventoryProduct product);

    CompletableFuture<InventoryProduct> update(InventoryProduct product);

    CompletableFuture<Void> delete(int id);
}
