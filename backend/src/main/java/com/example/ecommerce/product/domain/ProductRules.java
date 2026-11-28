package com.example.ecommerce.product.domain;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ProductRules {
  private ProductRules() {}

  public static Map<String, String> validate(ProductDraft p) {
    Map<String, String> errors = new LinkedHashMap<>();
    if (p.name() == null || p.name().isBlank()) {
      errors.put("name", "Name is required");
    } else if (p.name().trim().length() > 200) {
      errors.put("name", "Name must not exceed 200 characters");
    }
    if (p.sku() == null || p.sku().isBlank()) {
      errors.put("sku", "SKU is required");
    } else if (p.sku().trim().length() > 100) {
      errors.put("sku", "SKU must not exceed 100 characters");
    }
    if (p.category() != null && p.category().length() > 200) {
      errors.put("category", "Category must not exceed 200 characters");
    }
    if (p.price() == null
        || p.price().signum() < 0
        || p.price().scale() > 2
        || p.price().precision() - p.price().scale() > 17) {
      errors.put("price", "Price must be nonnegative with at most two decimal places");
    }
    if (p.stock() == null || p.stock() < 0) {
      errors.put("stock", "Stock must be a nonnegative integer");
    }
    if (p.weightKg() != null
        && (p.weightKg().signum() < 0
            || p.weightKg().scale() > 4
            || p.weightKg().precision() - p.weightKg().scale() > 15)) {
      errors.put("weightKg", "Weight must be nonnegative with at most four decimal places");
    }
    return errors;
  }
}
