package com.example.ecommerce.product.domain;

import java.math.BigDecimal;

public record ProductDraft(
    String name,
    String sku,
    String category,
    BigDecimal price,
    Integer stock,
    BigDecimal weightKg) {}
