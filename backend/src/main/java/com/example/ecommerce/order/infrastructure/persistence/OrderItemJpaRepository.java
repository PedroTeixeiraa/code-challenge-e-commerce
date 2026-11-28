package com.example.ecommerce.order.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemJpaRepository extends JpaRepository<OrderItemEntity, OrderItemId> {
  @Query(
      """
      select item
      from OrderItemEntity item
      where item.id.orderId = :orderId
      order by item.id.productId
      """)
  List<OrderItemEntity> findItemsForOrder(@Param("orderId") UUID orderId);
}
