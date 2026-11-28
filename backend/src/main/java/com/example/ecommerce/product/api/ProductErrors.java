package com.example.ecommerce.product.api;

import java.util.Map;

public final class ProductErrors {
  private ProductErrors() {}

  public static class Conflict extends RuntimeException {
    public Conflict(String message) {
      super(message);
    }
  }

  public static class Invalid extends RuntimeException {
    private final Map<String, String> errors;

    public Invalid(Map<String, String> errors) {
      super("Invalid product");
      this.errors = Map.copyOf(errors);
    }

    public Map<String, String> errors() {
      return errors;
    }
  }
}
