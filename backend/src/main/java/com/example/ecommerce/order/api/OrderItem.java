package com.example.ecommerce.order.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.UUID;

public record OrderItem(
    UUID productId,
    String name,
    String sku,
    int quantity,
    @JsonFormat(shape = JsonFormat.Shape.STRING) @Schema(type = "string", example = "\"10.00\"")
        BigDecimal unitPrice) {}
