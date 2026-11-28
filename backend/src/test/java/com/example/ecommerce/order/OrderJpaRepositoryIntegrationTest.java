package com.example.ecommerce.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.order.api.Order;
import com.example.ecommerce.order.api.OrderItem;
import com.example.ecommerce.order.infrastructure.persistence.OrderPersistenceAdapter;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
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
class OrderJpaRepositoryIntegrationTest {
  @Container
  static PostgreSQLContainer<?> database = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", database::getJdbcUrl);
    registry.add("spring.datasource.username", database::getUsername);
    registry.add("spring.datasource.password", database::getPassword);
  }

  @Autowired ApplicationContext context;

  @Autowired OrderPersistenceAdapter orders;

  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearTables() {
    jdbc.update("DELETE FROM checkout_requests");
    jdbc.update("DELETE FROM order_items");
    jdbc.update("DELETE FROM orders");
  }

  @Test
  void registersOrderAndOrderItemJpaRepositoryBeans() {
    assertTrue(context.containsBean("orderJpaRepository"));
    assertTrue(context.containsBean("orderItemJpaRepository"));
  }

  @Test
  void mapsMoneyAndPersistsOrderedItemSnapshotsWithCompositeIds() {
    UUID orderId = UUID.randomUUID();
    UUID secondProductId = UUID.randomUUID();
    UUID firstProductId = UUID.randomUUID();
    Order order =
        new Order(
            orderId,
            new BigDecimal("20.25"),
            List.of(
                new OrderItem(secondProductId, "Second", "SKU-2", 1, new BigDecimal("10.25")),
                new OrderItem(firstProductId, "First", "SKU-1", 2, new BigDecimal("5.00"))));

    orders.save(order);
    Order loaded = orders.load(orderId);

    assertEquals(orderId, loaded.id());
    assertEquals(new BigDecimal("20.25"), loaded.total());
    assertEquals(
        List.of(firstProductId, secondProductId).stream()
            .sorted(Comparator.comparing(UUID::toString))
            .toList(),
        loaded.items().stream().map(OrderItem::productId).toList());
    assertEquals(
        "First",
        loaded.items().stream()
            .filter(item -> item.productId().equals(firstProductId))
            .findFirst()
            .orElseThrow()
            .name());
    assertEquals(
        "SKU-2",
        loaded.items().stream()
            .filter(item -> item.productId().equals(secondProductId))
            .findFirst()
            .orElseThrow()
            .sku());
  }
}
