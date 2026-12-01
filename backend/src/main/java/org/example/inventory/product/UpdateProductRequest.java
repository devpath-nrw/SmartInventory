package org.example.inventory.product;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotNull @PositiveOrZero Integer quantity,
        @Schema(description = "Category code. Omission or null retains the current category.") ProductCategory category,
        @Schema(description = "Minimum stock. Omission or null retains the current threshold.") @PositiveOrZero Integer minimumStock
) {
}
