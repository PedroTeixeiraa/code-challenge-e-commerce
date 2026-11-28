package com.example.ecommerce.product.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ProductInput(
    @PlainText
        @NotBlank(message = "Name is required")
        @Size(max = 200, message = "Name must not exceed 200 characters")
        @Schema(
            description = "Required product name, trimmed before storage.",
            maxLength = 200,
            requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
    @PlainText
        @NotBlank(message = "SKU is required")
        @Size(max = 100, message = "SKU must not exceed 100 characters")
        @Schema(
            description = "Required unique SKU. It remains reserved after product removal.",
            maxLength = 100,
            requiredMode = Schema.RequiredMode.REQUIRED)
        String sku,
    @PlainText @Schema(description = "Optional plain-text product description.") String description,
    @PlainText
        @Size(max = 200, message = "Category must not exceed 200 characters")
        @Schema(description = "Optional product category.", maxLength = 200)
        String category,
    @NotNull
        @DecimalMin(
            value = "0.00",
            message = "Price must be nonnegative with at most two decimal places")
        @Digits(
            integer = 17,
            fraction = 2,
            message = "Price must be nonnegative with at most two decimal places")
        @Schema(
            description = "Nonnegative USD price with at most two decimal places.",
            minimum = "0",
            requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal price,
    @NotNull
        @Min(value = 0, message = "Stock must be a nonnegative integer")
        @Schema(
            description = "Nonnegative integer inventory count.",
            minimum = "0",
            requiredMode = Schema.RequiredMode.REQUIRED)
        Integer stock,
    @DecimalMin(
            value = "0.0000",
            message = "Weight must be nonnegative with at most four decimal places")
        @Digits(
            integer = 15,
            fraction = 4,
            message = "Weight must be nonnegative with at most four decimal places")
        @Schema(
            description =
                "Optional nonnegative product weight in kilograms, up to four decimal places.",
            minimum = "0")
        BigDecimal weightKg,
    @Schema(
            description = "Current product version; required for updates and omitted for creates.",
            minimum = "0")
        Long version) {
  public ProductInput(
      String name,
      String sku,
      String description,
      String category,
      BigDecimal price,
      Integer stock,
      BigDecimal weightKg) {
    this(name, sku, description, category, price, stock, weightKg, null);
  }
}
