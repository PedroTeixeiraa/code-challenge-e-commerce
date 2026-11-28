package com.example.ecommerce.imports.domain;

public record ImportError(long line, String sku, String field, String message) {}
