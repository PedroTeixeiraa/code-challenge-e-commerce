package com.example.ecommerce.order.domain;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class CheckoutPolicy {
  private CheckoutPolicy() {}

  public static void validate(List<CartItem> items) {
    if (items == null || items.isEmpty() || items.size() > 100) {
      throw new IllegalArgumentException("Cart must contain between 1 and 100 items");
    }
    Set<UUID> seen = new HashSet<>();
    for (CartItem item : items) {
      if (item == null
          || item.productId() == null
          || item.quantity() <= 0
          || item.unitPrice() == null
          || item.unitPrice().signum() < 0
          || item.unitPrice().scale() > 2)
        throw new IllegalArgumentException(
            "Each item requires a product, positive quantity and valid unit price");
      if (!seen.add(item.productId())) {
        throw new IllegalArgumentException("A product may only appear once in the cart");
      }
    }
  }

  public record CartItem(UUID productId, int quantity, BigDecimal unitPrice) {}
}
