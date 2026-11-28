package com.example.ecommerce.order.application;

import com.example.ecommerce.order.api.CheckoutErrors;
import com.example.ecommerce.order.api.CheckoutRequest;
import com.example.ecommerce.order.api.Order;
import com.example.ecommerce.order.api.OrderItem;
import com.example.ecommerce.order.domain.CheckoutPolicy;
import com.example.ecommerce.order.domain.CheckoutPolicy.CartItem;
import com.example.ecommerce.order.infrastructure.persistence.CheckoutRequestPersistenceAdapter;
import com.example.ecommerce.order.infrastructure.persistence.OrderPersistenceAdapter;
import com.example.ecommerce.product.api.ProductCatalog;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutService {
  private static final BigDecimal MAX_ORDER_TOTAL = new BigDecimal("99999999999999999.99");
  private final ProductCatalog products;
  private final CheckoutRequestPersistenceAdapter requests;
  private final OrderPersistenceAdapter orders;

  public CheckoutService(
      ProductCatalog products,
      CheckoutRequestPersistenceAdapter requests,
      OrderPersistenceAdapter orders) {
    this.products = products;
    this.requests = requests;
    this.orders = orders;
  }

  @Transactional
  public Order checkout(UUID key, CheckoutRequest request) {
    if (key == null || request == null) {
      throw new CheckoutErrors.Invalid("Idempotency-Key and cart are required");
    }
    try {
      CheckoutPolicy.validate(
          request.items() == null
              ? null
              : request.items().stream()
                  .map(item ->
                      item == null
                          ? null
                          : new CartItem(item.productId(), item.quantity(), item.unitPrice()))
                  .toList());
    } catch (IllegalArgumentException error) {
      throw new CheckoutErrors.Invalid(error.getMessage());
    }
    List<CheckoutRequest.Item> items =
        request.items().stream()
            .sorted(Comparator.comparing(item -> item.productId().toString()))
            .toList();
    String hash = hash(items);
    if (!requests.reserve(key, hash)) {
      CheckoutRequestPersistenceAdapter.Prior prior = requests.findRequest(key);
      if (!hash.equals(prior.hash())) {
        throw conflict(
            "IDEMPOTENCY_CONFLICT", "Idempotency key was already used for a different cart");
      }
      UUID orderId = prior.orderId();
      if (orderId == null) {
        throw conflict("CHECKOUT_IN_PROGRESS", "Checkout is still processing");
      }
      return orders.load(orderId);
    }
    List<OrderItem> snapshots = new ArrayList<>();
    List<CheckoutErrors.PriceChange> changes = new ArrayList<>();
    BigDecimal total = BigDecimal.ZERO;
    Map<UUID, ProductCatalog.CatalogProduct> locked = new HashMap<>();
    products
        .lockProductsForCheckout(items.stream().map(CheckoutRequest.Item::productId).toList())
        .forEach(product -> locked.put(product.id(), product));
    for (CheckoutRequest.Item item : items) {
      ProductCatalog.CatalogProduct p = locked.get(item.productId());
      if (p == null || p.deleted()) {
        throw conflict("PRODUCT_UNAVAILABLE", "A product is no longer available");
      }
      if (p.stock() < item.quantity()) {
        throw conflict("INSUFFICIENT_STOCK", "Insufficient stock for " + p.name());
      }
      if (p.price().compareTo(item.unitPrice()) != 0) {
        changes.add(new CheckoutErrors.PriceChange(p.id(), p.price()));
      }
      snapshots.add(new OrderItem(p.id(), p.name(), p.sku(), item.quantity(), p.price()));
      total = total.add(p.price().multiply(BigDecimal.valueOf(item.quantity())));
    }
    if (!changes.isEmpty()) {
      throw new CheckoutErrors.Conflict(
          "PRICE_CHANGED", "Prices have changed. Review them before placing your order.", changes);
    }
    if (total.compareTo(MAX_ORDER_TOTAL) > 0) {
      throw conflict(
          "ORDER_TOTAL_EXCEEDED", "The order total exceeds the maximum supported amount");
    }
    UUID orderId = UUID.randomUUID();
    Map<UUID, Integer> quantities = new LinkedHashMap<>();
    for (OrderItem item : snapshots) {
      quantities.put(item.productId(), item.quantity());
    }
    Order order = new Order(orderId, total, snapshots);
    orders.save(order);
    requests.setOrder(key, orderId);
    products.decrementStock(quantities);
    return order;
  }

  private static CheckoutErrors.Conflict conflict(String code, String message) {
    return new CheckoutErrors.Conflict(code, message, List.of());
  }

  private static String hash(List<CheckoutRequest.Item> items) {
    StringBuilder value = new StringBuilder();
    for (CheckoutRequest.Item item : items) {
      value
          .append(item.productId())
          .append('|')
          .append(item.quantity())
          .append('|')
          .append(item.unitPrice().stripTrailingZeros().toPlainString())
          .append(';');
    }
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(value.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
