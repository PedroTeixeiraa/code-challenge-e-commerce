package com.example.ecommerce.order.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CheckoutRequestJpaRepository
    extends JpaRepository<CheckoutRequestEntity, UUID>, CheckoutRequestReservationRepository {
  @Modifying
  @Query(
      """
      update CheckoutRequestEntity request
      set request.orderId = :orderId
      where request.idempotencyKey = :key
      """)
  int setOrder(@Param("key") UUID key, @Param("orderId") UUID orderId);
}
