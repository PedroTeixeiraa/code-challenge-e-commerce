package com.example.ecommerce.product.api;

import java.util.Map;

public record ProductValidationError(String message, Map<String, String> errors) {}
