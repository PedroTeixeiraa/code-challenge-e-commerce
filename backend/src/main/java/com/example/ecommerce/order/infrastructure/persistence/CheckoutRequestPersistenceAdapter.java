package com.example.ecommerce.order.infrastructure.persistence;

import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class CheckoutRequestPersistenceAdapter {
  private final CheckoutRequestJpaRepository requests;

  public CheckoutRequestPersistenceAdapter(CheckoutRequestJpaRepository requests) {
    this.requests = requests;
  }

  @Transactional
  public boolean reserve(UUID key, String requestHash) {
    return requests.reserveIfAbsent(key, requestHash);
  }

  @Transactional(readOnly = true)
  public Prior findRequest(UUID key) {
    CheckoutRequestEntity request =
        requests
            .findById(key)
            .orElseThrow(() -> new IllegalStateException("Idempotency reservation was not found"));
    return new Prior(request.requestHash(), request.orderId());
  }

  @Transactional
  public void setOrder(UUID key, UUID orderId) {
    requests.setOrder(key, orderId);
  }

  public record Prior(String hash, UUID orderId) {}
}
