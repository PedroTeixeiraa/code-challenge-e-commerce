package com.example.ecommerce;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.ecommerce.product.api.Product;
import com.example.ecommerce.product.api.ProductErrors;
import com.example.ecommerce.product.api.ProductInput;
import com.example.ecommerce.product.application.ProductApplicationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class MarketplaceApiIntegrationTest {
  @Container
  static PostgreSQLContainer<?> database = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", database::getJdbcUrl);
    registry.add("spring.datasource.username", database::getUsername);
    registry.add("spring.datasource.password", database::getPassword);
  }

  @Autowired MockMvc mockMvc;

  @Autowired JdbcTemplate jdbc;

  @Autowired ObjectMapper objectMapper;

  @Autowired ProductApplicationService products;

  @BeforeEach
  void clearDatabase() {
    jdbc.update("DELETE FROM checkout_requests");
    jdbc.update("DELETE FROM order_items");
    jdbc.update("DELETE FROM orders");
    jdbc.update("DELETE FROM import_jobs");
    jdbc.update("DELETE FROM products");
  }

  @Test
  void fullApplicationExposesOpenApiDescription() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.info.title").value("E-commerce Marketplace API"))
        .andExpect(jsonPath("$.paths['/api/orders'].post").exists());
  }

  @Test
  void removedProductKeepsItsSkuReserved() throws Exception {
    String product =
        """
        {"name":"Marketplace item","sku":"  SKU-REUSE  ","price":19.99,"stock":4}
        """;
    String created =
        mockMvc
            .perform(post("/api/products").contentType("application/json").content(product))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID id = UUID.fromString(objectMapper.readTree(created).get("id").asText());

    mockMvc.perform(delete("/api/products/{id}", id)).andExpect(status().isNoContent());

    mockMvc
        .perform(
            post("/api/products")
                .contentType("application/json")
                .content(
                    """
                    {"name":"Replacement","sku":"SKU-REUSE","price":12.00,"stock":1}
                    """))
        .andExpect(status().isConflict());

    assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM products", Integer.class));
    assertEquals(
        0,
        jdbc.queryForObject("SELECT count(*) FROM products WHERE deleted = false", Integer.class));
  }

  @Test
  void invalidCsvImportRejectsTheWholeBatch() throws Exception {
    String csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "Valid item,V-1,,,10.00,2,\n"
            + "Invalid item,I-1,,,free,2,\n";
    MockMultipartFile file =
        new MockMultipartFile("file", "products.csv", "text/csv", csv.getBytes());

    String submitted =
        mockMvc
            .perform(multipart("/api/imports").file(file))
            .andExpect(status().isAccepted())
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID jobId = UUID.fromString(objectMapper.readTree(submitted).get("id").asText());

    JsonNode job = waitForTerminalJob(jobId);

    assertEquals("REJECTED", job.get("status").asText());
    assertEquals(0, job.get("importedCount").asInt());
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM products", Integer.class));
  }

  @Test
  void importsSqlLookingTextAsLiteralData() throws Exception {
    String script = "O'Brien item";
    String sql = "'); DROP TABLE products; --";
    String csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + script
            + ",SAFE-1,"
            + sql
            + ",tools,10.00,2,\n";
    MockMultipartFile file =
        new MockMultipartFile("file", "literal.csv", "text/csv", csv.getBytes());

    String submitted =
        mockMvc
            .perform(multipart("/api/imports").file(file))
            .andExpect(status().isAccepted())
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID jobId = UUID.fromString(objectMapper.readTree(submitted).get("id").asText());

    JsonNode job = waitForTerminalJob(jobId);

    assertEquals("SUCCEEDED", job.get("status").asText());
    assertEquals(1, job.get("importedCount").asInt());
    mockMvc
        .perform(get("/api/products").param("query", script))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].name").value(script))
        .andExpect(jsonPath("$.content[0].description").value(sql));
    assertEquals(
        1,
        jdbc.queryForObject("SELECT count(*) FROM products WHERE sku=?", Integer.class, "SAFE-1"));
  }

  @Test
  void rejectsScriptImportWithoutPersistingOtherRows() throws Exception {
    String csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "Valid,V-1,,,10.00,1,\n"
            + "<script>alert(1)</script>,BAD,,,10.00,1,\n";
    MockMultipartFile file =
        new MockMultipartFile(
            "file",
            "unsafe.csv",
            "text/csv",
            csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String submitted =
        mockMvc
            .perform(multipart("/api/imports").file(file))
            .andExpect(status().isAccepted())
            .andReturn()
            .getResponse()
            .getContentAsString();
    JsonNode job =
        waitForTerminalJob(UUID.fromString(objectMapper.readTree(submitted).get("id").asText()));
    assertEquals("REJECTED", job.get("status").asText());
    assertEquals("name", job.get("errors").get(0).get("field").asText());
    assertEquals(3, job.get("errors").get(0).get("line").asInt());
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM products", Integer.class));
  }

  @Test
  void directProductWritesRejectMarkup() {
    ProductInput unsafe =
        new ProductInput("<script>alert(1)</script>", "BAD", null, null, BigDecimal.ONE, 1, null);
    assertThrows(ProductErrors.Invalid.class, () -> products.create(unsafe));
    Product current =
        products.create(new ProductInput("Safe", "SAFE", null, null, BigDecimal.ONE, 1, null));
    ProductInput update =
        new ProductInput(
            "Safe",
            "SAFE",
            "<img src=x onerror=alert(1)>",
            null,
            BigDecimal.ONE,
            1,
            null,
            current.version());
    assertThrows(ProductErrors.Invalid.class, () -> products.update(current.id(), update));
    assertEquals(null, products.get(current.id()).description());
  }

  @Test
  void httpProductWritesRejectMarkupWithFieldErrors() throws Exception {
    ProductInput unsafe =
        new ProductInput(
            "Safe", "HTTP", "&lt;script&gt;alert(1)&lt;/script&gt;", null, BigDecimal.ONE, 1, null);
    mockMvc
        .perform(
            post("/api/products")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(unsafe)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.description").exists());
    Product current =
        products.create(new ProductInput("Safe", "HTTP", null, null, BigDecimal.ONE, 1, null));
    ProductInput update =
        new ProductInput(
            "Safe",
            "HTTP",
            "<svg onload=alert(1)>",
            null,
            BigDecimal.ONE,
            1,
            null,
            current.version());
    mockMvc
        .perform(
            put("/api/products/{id}", current.id())
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(update)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.description").exists());
  }

  @Test
  void combinesCatalogAndCsvErrorsInPhysicalLineOrder() throws Exception {
    products.create(new ProductInput("Reserved", "RESERVED", null, null, BigDecimal.ONE, 1, null));
    String csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "Reserved,RESERVED,,,1.00,1,\n"
            + "Bad,BAD,,,free,1,\n";
    MockMultipartFile file =
        new MockMultipartFile(
            "file",
            "ordered.csv",
            "text/csv",
            csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String submitted =
        mockMvc
            .perform(multipart("/api/imports").file(file))
            .andExpect(status().isAccepted())
            .andReturn()
            .getResponse()
            .getContentAsString();
    JsonNode job =
        waitForTerminalJob(UUID.fromString(objectMapper.readTree(submitted).get("id").asText()));
    assertEquals("REJECTED", job.get("status").asText());
    assertEquals(2, job.get("errors").get(0).get("line").asInt());
    assertEquals(3, job.get("errors").get(1).get("line").asInt());
  }

  private JsonNode waitForTerminalJob(UUID jobId) throws Exception {
    Instant deadline = Instant.now().plusSeconds(10);
    JsonNode job;
    do {
      String response =
          mockMvc
              .perform(get("/api/imports/{id}", jobId))
              .andExpect(status().isOk())
              .andReturn()
              .getResponse()
              .getContentAsString();
      job = objectMapper.readTree(response);
      String status = job.get("status").asText();
      if ("SUCCEEDED".equals(status) || "REJECTED".equals(status) || "FAILED".equals(status))
        return job;
      Thread.sleep(50);
    } while (Instant.now().isBefore(deadline));
    throw new AssertionError("Import job did not reach a terminal status: " + job);
  }
}
