package com.example.ecommerce.imports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.imports.application.ImportService;
import java.time.Instant;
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
class ImportJobJpaRepositoryIntegrationTest {
  @Container
  static PostgreSQLContainer<?> database = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", database::getJdbcUrl);
    registry.add("spring.datasource.username", database::getUsername);
    registry.add("spring.datasource.password", database::getPassword);
  }

  @Autowired ApplicationContext context;

  @Autowired ImportService imports;

  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearTables() {
    jdbc.update("DELETE FROM checkout_requests");
    jdbc.update("DELETE FROM order_items");
    jdbc.update("DELETE FROM orders");
    jdbc.update("DELETE FROM import_jobs");
    jdbc.update("DELETE FROM products");
  }

  @Test
  void registersAnImportJobJpaRepositoryBean() {
    assertTrue(context.containsBean("importJobJpaRepository"));
  }

  @Test
  void importsProductsAndPersistsTerminalJobState() throws Exception {
    String csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "Imported item,IMPORT-1,plain text,tools,10.25,3,1.2500\n";
    ImportService.Job submitted =
        imports.submit(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    ImportService.Job completed = awaitTerminal(submitted.id());

    assertEquals("SUCCEEDED", completed.status());
    assertEquals(1, completed.importedCount());
    assertTrue(completed.errors().isEmpty());
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT count(*) FROM products WHERE sku = ?", Integer.class, "IMPORT-1"));
    assertEquals(
        0,
        jdbc.queryForObject(
            "SELECT count(*) FROM import_jobs WHERE id = ? AND file_content IS NOT NULL",
            Integer.class,
            submitted.id()));
  }

  @Test
  void persistsValidationErrorsAsJsonAndClearsUploadedBytes() throws Exception {
    String csv = "wrong,header\ninvalid\n";
    ImportService.Job submitted =
        imports.submit(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    ImportService.Job rejected = awaitTerminal(submitted.id());

    assertEquals("REJECTED", rejected.status());
    assertFalse(rejected.errors().isEmpty());
    assertTrue(
        jdbc.queryForObject(
            "SELECT errors LIKE '%Expected header%' FROM import_jobs WHERE id = ?",
            Boolean.class, submitted.id()));
    assertFalse(
        jdbc.queryForObject(
            "SELECT file_content IS NOT NULL FROM import_jobs WHERE id = ?",
            Boolean.class,
            submitted.id()));
  }

  private ImportService.Job awaitTerminal(java.util.UUID id) throws Exception {
    Instant deadline = Instant.now().plusSeconds(10);
    ImportService.Job job;
    do {
      job = imports.get(id);
      if ("SUCCEEDED".equals(job.status())
          || "REJECTED".equals(job.status())
          || "FAILED".equals(job.status())) {
        return job;
      }
      Thread.sleep(50);
    } while (Instant.now().isBefore(deadline));
    throw new AssertionError("Import did not reach a terminal state: " + job.status());
  }
}
