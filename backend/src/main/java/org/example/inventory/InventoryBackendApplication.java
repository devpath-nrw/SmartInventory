package org.example.inventory;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "SmartInventory API", version = "v1",
        description = "Manage inventory products and stock levels. Prices are in EUR."))
public class InventoryBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(InventoryBackendApplication.class, args);
    }
}
