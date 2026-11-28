package com.example.ecommerce.order.infrastructure.persistence;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class OrderItemId implements Serializable {
  private UUID orderId;
  private UUID productId;

  protected OrderItemId() {}

  public OrderItemId(UUID orderId, UUID productId) {
    this.orderId = orderId;
    this.productId = productId;
  }

  public UUID orderId() {
    return orderId;
  }

  public UUID productId() {
    return productId;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof OrderItemId that)) {
      return false;
    }
    return Objects.equals(orderId, that.orderId) && Objects.equals(productId, that.productId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(orderId, productId);
  }
}
