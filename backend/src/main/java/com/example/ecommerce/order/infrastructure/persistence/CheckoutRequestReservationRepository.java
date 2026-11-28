package com.example.ecommerce.order.infrastructure.persistence;

import java.util.UUID;

public interface CheckoutRequestReservationRepository {
  boolean reserveIfAbsent(UUID key, String requestHash);
}
