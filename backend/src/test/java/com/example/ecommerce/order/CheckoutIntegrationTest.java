package com.example.ecommerce.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.order.api.CheckoutErrors;
import com.example.ecommerce.order.api.CheckoutRequest;
import com.example.ecommerce.order.application.CheckoutService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class CheckoutIntegrationTest {
  @Container
  static PostgreSQLContainer<?> database = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", database::getJdbcUrl);
    registry.add("spring.datasource.username", database::getUsername);
    registry.add("spring.datasource.password", database::getPassword);
  }

  @Autowired CheckoutService service;

  @Autowired ApplicationContext context;

  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearDatabase() {
    jdbc.update("DELETE FROM checkout_requests");
    jdbc.update("DELETE FROM order_items");
    jdbc.update("DELETE FROM orders");
    jdbc.update("DELETE FROM products");
  }

  private UUID insertProduct(int stock) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO products (id, name, sku, price, stock) VALUES (?, ?, ?, ?, ?)",
        id,
        "Product",
        id.toString(),
        new BigDecimal("10.00"),
        stock);
    return id;
  }

  private CheckoutRequest request(UUID productId, int quantity, String price) {
    return new CheckoutRequest(
        List.of(new CheckoutRequest.Item(productId, quantity, new BigDecimal(price))));
  }

  private int stock(UUID productId) {
    return jdbc.queryForObject("SELECT stock FROM products WHERE id = ?", Integer.class, productId);
  }

  private int orderCount() {
    return jdbc.queryForObject("SELECT count(*) FROM orders", Integer.class);
  }

  @Test
  void retryReturnsTheSameOrderWithoutDeductingStockTwice() {
    UUID productId = insertProduct(5);
    UUID key = UUID.randomUUID();

    var first = service.checkout(key, request(productId, 2, "10.00"));
    var retry = service.checkout(key, request(productId, 2, "10.0"));

    assertEquals(first.id(), retry.id());
    assertEquals(3, stock(productId));
    assertEquals(1, orderCount());
    assertEquals(
        "IDEMPOTENCY_CONFLICT",
        assertThrows(
                CheckoutErrors.Conflict.class,
                () -> service.checkout(key, request(productId, 1, "10.00")))
            .code());
  }

  @Test
  void changedPriceDoesNotCreateAnOrderOrReserveStock() {
    UUID productId = insertProduct(5);

    var error =
        assertThrows(
            CheckoutErrors.Conflict.class,
            () -> service.checkout(UUID.randomUUID(), request(productId, 2, "9.00")));

    assertEquals("PRICE_CHANGED", error.code());
    assertEquals(5, stock(productId));
    assertEquals(0, orderCount());
  }

  @Test
  void insufficientStockRollsBackTheWholeCart() {
    UUID availableProductId = insertProduct(2);
    UUID unavailableProductId = insertProduct(0);
    var request =
        new CheckoutRequest(
            List.of(
                new CheckoutRequest.Item(availableProductId, 1, new BigDecimal("10.00")),
                new CheckoutRequest.Item(unavailableProductId, 1, new BigDecimal("10.00"))));

    var error =
        assertThrows(
            CheckoutErrors.Conflict.class, () -> service.checkout(UUID.randomUUID(), request));

    assertEquals("INSUFFICIENT_STOCK", error.code());
    assertEquals(2, stock(availableProductId));
    assertEquals(0, orderCount());
  }

  @Test
  void excessiveOrderTotalDoesNotChangeStock() {
    UUID productId = insertProduct(2);
    jdbc.update(
        "UPDATE products SET price = ? WHERE id = ?",
        new BigDecimal("99999999999999999.99"),
        productId);

    var error =
        assertThrows(
            CheckoutErrors.Conflict.class,
            () ->
                service.checkout(UUID.randomUUID(), request(productId, 2, "99999999999999999.99")));

    assertEquals("ORDER_TOTAL_EXCEEDED", error.code());
    assertEquals(2, stock(productId));
    assertEquals(0, orderCount());
  }

  @Test
  void registersCheckoutRequestJpaRepositoryBean() {
    assertTrue(context.containsBean("checkoutRequestJpaRepository"));
  }

  @Test
  void reportsPreviouslyCommittedReservationWithoutAnOrderAsInProgress() throws Exception {
    UUID productId = insertProduct(3);
    UUID key = UUID.randomUUID();
    CheckoutRequest checkout = request(productId, 1, "10.00");
    String hash =
        java.util.HexFormat.of()
            .formatHex(
                java.security.MessageDigest.getInstance("SHA-256")
                    .digest(
                        (productId + "|1|10;").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    jdbc.update(
        "INSERT INTO checkout_requests (idempotency_key, request_hash) VALUES (?, ?)", key, hash);

    CheckoutErrors.Conflict error =
        assertThrows(CheckoutErrors.Conflict.class, () -> service.checkout(key, checkout));

    assertEquals("CHECKOUT_IN_PROGRESS", error.code());
    assertEquals(3, stock(productId));
    assertEquals(0, orderCount());
  }

  @Test
  void concurrentDifferentCartsUsingOneKeyCreateAtMostOneOrder() throws Exception {
    UUID firstProductId = insertProduct(3);
    UUID secondProductId = insertProduct(3);
    UUID key = UUID.randomUUID();
    var gate = new CountDownLatch(1);
    Callable<String> firstPurchase = () -> checkoutResult(gate, key, firstProductId);
    Callable<String> secondPurchase = () -> checkoutResult(gate, key, secondProductId);

    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(firstPurchase);
      var second = executor.submit(secondPurchase);
      gate.countDown();

      List<String> results = List.of(first.get(), second.get());
      assertEquals(1, results.stream().filter(result -> result.startsWith("ORDER:")).count());
      assertEquals(1, results.stream().filter("IDEMPOTENCY_CONFLICT"::equals).count());
    }

    assertEquals(1, orderCount());
    assertEquals(5, stock(firstProductId) + stock(secondProductId));
  }

  private String checkoutResult(CountDownLatch gate, UUID key, UUID productId) throws Exception {
    gate.await();
    try {
      return "ORDER:" + service.checkout(key, request(productId, 1, "10.00")).id();
    } catch (CheckoutErrors.Conflict error) {
      return error.code();
    }
  }

  @Test
  void simultaneousBuyersCannotOversellTheLastUnit() throws Exception {
    UUID productId = insertProduct(1);
    var gate = new CountDownLatch(1);
    Callable<Boolean> purchase =
        () -> {
          gate.await();
          try {
            service.checkout(UUID.randomUUID(), request(productId, 1, "10.00"));
            return true;
          } catch (CheckoutErrors.Conflict error) {
            return false;
          }
        };

    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(purchase);
      var second = executor.submit(purchase);
      gate.countDown();

      assertNotEquals(first.get(), second.get());
    }

    assertEquals(0, stock(productId));
    assertEquals(1, orderCount());
  }

  @Test
  void simultaneousRetriesWithTheSameKeyShareOneOrder() throws Exception {
    UUID productId = insertProduct(4);
    UUID key = UUID.randomUUID();
    var gate = new CountDownLatch(1);
    Callable<UUID> purchase =
        () -> {
          gate.await();
          return service.checkout(key, request(productId, 1, "10.00")).id();
        };

    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(purchase);
      var second = executor.submit(purchase);
      gate.countDown();

      assertEquals(first.get(), second.get());
    }

    assertEquals(3, stock(productId));
    assertEquals(1, orderCount());
  }
}
