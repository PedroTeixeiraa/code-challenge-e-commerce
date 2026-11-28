package com.example.ecommerce.order.infrastructure.persistence;

import com.example.ecommerce.order.api.OrderItem;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
public class OrderItemEntity {
  @EmbeddedId private OrderItemId id;

  @Column(nullable = false, columnDefinition = "text")
  private String name;

  @Column(nullable = false, columnDefinition = "text")
  private String sku;

  @Column(nullable = false)
  private int quantity;

  @Column(name = "unit_price", nullable = false, precision = 19, scale = 2)
  private BigDecimal unitPrice;

  protected OrderItemEntity() {}

  public static OrderItemEntity from(java.util.UUID orderId, OrderItem item) {
    OrderItemEntity entity = new OrderItemEntity();
    entity.id = new OrderItemId(orderId, item.productId());
    entity.name = item.name();
    entity.sku = item.sku();
    entity.quantity = item.quantity();
    entity.unitPrice = item.unitPrice();
    return entity;
  }

  public OrderItemId id() {
    return id;
  }

  public String name() {
    return name;
  }

  public String sku() {
    return sku;
  }

  public int quantity() {
    return quantity;
  }

  public BigDecimal unitPrice() {
    return unitPrice;
  }
}
