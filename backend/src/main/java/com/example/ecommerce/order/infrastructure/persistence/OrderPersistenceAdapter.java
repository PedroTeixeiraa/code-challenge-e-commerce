package com.example.ecommerce.order.infrastructure.persistence;

import com.example.ecommerce.order.api.Order;
import com.example.ecommerce.order.api.OrderItem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class OrderPersistenceAdapter {
  private final OrderJpaRepository orders;
  private final OrderItemJpaRepository items;

  public OrderPersistenceAdapter(OrderJpaRepository orders, OrderItemJpaRepository items) {
    this.orders = orders;
    this.items = items;
  }

  @Transactional
  public void save(Order order) {
    orders.saveAndFlush(OrderEntity.from(order));
    List<OrderItemEntity> itemEntities = new ArrayList<>(order.items().size());
    for (OrderItem item : order.items()) {
      itemEntities.add(OrderItemEntity.from(order.id(), item));
    }
    items.saveAll(itemEntities);
  }

  @Transactional(readOnly = true)
  public Order load(UUID id) {
    OrderEntity order =
        orders.findById(id).orElseThrow(() -> new IllegalArgumentException("Order not found"));
    List<OrderItem> orderItems =
        items.findItemsForOrder(id).stream().map(this::toOrderItem).toList();
    return new Order(order.id(), order.total(), orderItems);
  }

  private OrderItem toOrderItem(OrderItemEntity item) {
    return new OrderItem(
        item.id().productId(), item.name(), item.sku(), item.quantity(), item.unitPrice());
  }
}
