package com.example.ecommerce.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.product.api.ProductCatalog;
import com.example.ecommerce.product.api.ProductErrors;
import com.example.ecommerce.product.api.ProductInput;
import com.example.ecommerce.product.application.ProductApplicationService;
import java.math.BigDecimal;
import java.util.List;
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
class ProductJpaRepositoryIntegrationTest {
  @Container
  static PostgreSQLContainer<?> database = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", database::getJdbcUrl);
    registry.add("spring.datasource.username", database::getUsername);
    registry.add("spring.datasource.password", database::getPassword);
  }

  @Autowired ApplicationContext context;

  @Autowired ProductApplicationService products;

  @Autowired JdbcTemplate jdbc;

  @Autowired ProductCatalog catalog;

  @BeforeEach
  void clearProducts() {
    jdbc.update("DELETE FROM products");
  }

  @Test
  void registersAProductJpaRepositoryBean() {
    assertTrue(context.containsBean("productJpaRepository"));
  }

  @Test
  void searchTreatsSqlLikeWildcardsAsLiteralCharactersAndKeepsPaging() {
    products.create(product("Literal %_ product", "LITERAL-1"));
    products.create(product("Ordinary product", "ORDINARY-1"));

    assertEquals(
        List.of("LITERAL-1"),
        products.search("%", 0, 1).content().stream().map(item -> item.sku()).toList());
    assertEquals(
        List.of("LITERAL-1"),
        products.search("_", 0, 10).content().stream().map(item -> item.sku()).toList());
    assertEquals(1, products.search("%", 0, 10).totalElements());
  }

  @Test
  void deletedSkuRemainsReservedAndUpdateIncrementsVersion() {
    var created = products.create(product("Versioned item", "VERSION-1"));
    var updated =
        products.update(
            created.id(),
            new ProductInput(
                "Versioned item",
                "VERSION-1",
                "Updated",
                "tools",
                new BigDecimal("12.34"),
                5,
                new BigDecimal("1.2500"),
                created.version()));

    assertEquals(created.version() + 1, updated.version());
    assertEquals(new BigDecimal("12.34"), updated.price());
    assertEquals(new BigDecimal("1.2500"), updated.weightKg());
    assertEquals(5, updated.stock());

    assertThrows(
        ProductErrors.Conflict.class,
        () ->
            products.update(
                created.id(),
                new ProductInput(
                    "Versioned item",
                    "VERSION-1",
                    "Stale",
                    "tools",
                    new BigDecimal("12.34"),
                    5,
                    new BigDecimal("1.2500"),
                    created.version())));

    products.delete(created.id());

    assertTrue(catalog.findReservedSkus(List.of("VERSION-1")).contains("VERSION-1"));
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT count(*) FROM products WHERE sku = ? AND deleted = true",
            Integer.class,
            "VERSION-1"));
  }

  private ProductInput product(String name, String sku) {
    return new ProductInput(name, sku, null, "general", new BigDecimal("10.00"), 3, null);
  }
}
