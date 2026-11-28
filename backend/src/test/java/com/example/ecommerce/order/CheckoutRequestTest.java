package com.example.ecommerce.order;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.ecommerce.order.api.CheckoutRequest;
import com.example.ecommerce.order.domain.CheckoutPolicy;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CheckoutRequestTest {
  @Test
  void rejectsRepeatedProductsInOneCart() {
    UUID productId = UUID.randomUUID();
    var item = new CheckoutRequest.Item(productId, 1, new BigDecimal("10.00"));
    var request = new CheckoutRequest(List.of(item, item));

    assertThrows(IllegalArgumentException.class, () -> validate(request));
  }

  @Test
  void rejectsZeroQuantity() {
    var item = new CheckoutRequest.Item(UUID.randomUUID(), 0, new BigDecimal("10.00"));

    assertThrows(
        IllegalArgumentException.class, () -> validate(new CheckoutRequest(List.of(item))));
  }

  @Test
  void rejectsNegativeUnitPrice() {
    var item = new CheckoutRequest.Item(UUID.randomUUID(), 1, new BigDecimal("-0.01"));

    assertThrows(
        IllegalArgumentException.class, () -> validate(new CheckoutRequest(List.of(item))));
  }

  @Test
  void rejectsUnitPriceWithMoreThanTwoFractionalDigits() {
    var item = new CheckoutRequest.Item(UUID.randomUUID(), 1, new BigDecimal("10.001"));

    assertThrows(
        IllegalArgumentException.class, () -> validate(new CheckoutRequest(List.of(item))));
  }

  @Test
  void rejectsAnEmptyCart() {
    assertThrows(IllegalArgumentException.class, () -> validate(new CheckoutRequest(List.of())));
  }

  private static void validate(CheckoutRequest request) {
    CheckoutPolicy.validate(
        request.items() == null
            ? null
            : request.items().stream()
                .map(item ->
                    item == null
                        ? null
                        : new CheckoutPolicy.CartItem(
                            item.productId(), item.quantity(), item.unitPrice()))
                .toList());
  }
}
