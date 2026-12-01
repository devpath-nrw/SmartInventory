package org.example.inventory.product;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotNull @Positive Integer id,
        @NotBlank @Size(max = 100) String name,
        @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotNull @PositiveOrZero Integer quantity,
        @Schema(description = "Category code. Omission or null uses OTHER.") ProductCategory category,
        @Schema(description = "Minimum stock. Omission or null uses zero.") @PositiveOrZero Integer minimumStock
) {
    public CreateProductRequest(Integer id, String name, BigDecimal price, Integer quantity) {
        this(id, name, price, quantity, null, null);
    }
}
