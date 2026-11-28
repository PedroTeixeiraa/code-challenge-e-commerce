package com.example.ecommerce.order.api;

import java.util.List;
import java.util.UUID;

public final class CheckoutErrors {
  private CheckoutErrors() {}

  public record PriceChange(UUID productId, java.math.BigDecimal unitPrice) {}

  public record ErrorResponse(String code, String message, List<PriceChange> items) {}

  public static class Conflict extends RuntimeException {
    private final String code;
    private final List<PriceChange> items;

    public Conflict(String code, String message, List<PriceChange> items) {
      super(message);
      this.code = code;
      this.items = items;
    }

    public String code() {
      return code;
    }

    public List<PriceChange> items() {
      return items;
    }
  }

  public static class Invalid extends RuntimeException {
    public Invalid(String message) {
      super(message);
    }
  }
}
