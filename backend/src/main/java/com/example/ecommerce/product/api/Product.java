package com.example.ecommerce.product.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.util.UUID;

public record Product(
    UUID id,
    String name,
    String sku,
    String description,
    String category,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
    int stock,
    BigDecimal weightKg,
    long version) {}
