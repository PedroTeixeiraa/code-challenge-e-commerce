package com.example.ecommerce.order.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class CheckoutRequestReservationRepositoryImpl
    implements CheckoutRequestReservationRepository {
  private static final String RESERVE_SQL =
      """
      INSERT INTO checkout_requests (idempotency_key, request_hash)
      VALUES (:key, :requestHash)
      ON CONFLICT DO NOTHING
      """;

  private final EntityManager entityManager;

  public CheckoutRequestReservationRepositoryImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public boolean reserveIfAbsent(UUID key, String requestHash) {
    return entityManager
            .createNativeQuery(RESERVE_SQL)
            .setParameter("key", key)
            .setParameter("requestHash", requestHash)
            .executeUpdate()
        == 1;
  }
}
