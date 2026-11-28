package com.example.ecommerce.order.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record Order(
    UUID id,
    @JsonFormat(shape = JsonFormat.Shape.STRING) @Schema(type = "string", example = "\"25.00\"")
        BigDecimal total,
    List<OrderItem> items) {}
