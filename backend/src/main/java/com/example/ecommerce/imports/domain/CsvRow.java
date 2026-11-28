package com.example.ecommerce.imports.domain;

import java.math.BigDecimal;

public record CsvRow(
    long line,
    String name,
    String sku,
    String description,
    String category,
    BigDecimal price,
    int stock,
    BigDecimal weight) {}
