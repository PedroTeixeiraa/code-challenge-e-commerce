package com.example.ecommerce.order.infrastructure.persistence;

import com.example.ecommerce.order.api.Order;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class OrderEntity {
  @Id private UUID id;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal total;

  @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
  private Instant createdAt;

  protected OrderEntity() {}

  public static OrderEntity from(Order order) {
    OrderEntity entity = new OrderEntity();
    entity.id = order.id();
    entity.total = order.total();
    return entity;
  }

  public UUID id() {
    return id;
  }

  public BigDecimal total() {
    return total;
  }

  public Instant createdAt() {
    return createdAt;
  }
}
