package com.example.jpatest;

import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class JpaSchemaMismatchIntegrationTest {
  @Container
  static PostgreSQLContainer<?> database = new PostgreSQLContainer<>("postgres:16-alpine");

  @Test
  void validationFailsWhenAnEntityMapsAColumnThatFlywayDidNotCreate() {
    Flyway.configure()
        .dataSource(database.getJdbcUrl(), database.getUsername(), database.getPassword())
        .locations("classpath:db/migration")
        .load()
        .migrate();

    Map<String, Object> settings =
        Map.of(
            AvailableSettings.JAKARTA_JDBC_URL, database.getJdbcUrl(),
            AvailableSettings.JAKARTA_JDBC_USER, database.getUsername(),
            AvailableSettings.JAKARTA_JDBC_PASSWORD, database.getPassword(),
            AvailableSettings.HBM2DDL_AUTO, "validate",
            AvailableSettings.DIALECT, "org.hibernate.dialect.PostgreSQLDialect");
    StandardServiceRegistry registry =
        new StandardServiceRegistryBuilder().applySettings(settings).build();

    try {
      var metadata =
          new MetadataSources(registry)
              .addAnnotatedClass(MismatchedProductEntity.class)
              .buildMetadata();

      assertThrows(
          SchemaManagementException.class,
          () -> SchemaManagementToolCoordinator.process(metadata, registry, settings, null));
    } finally {
      StandardServiceRegistryBuilder.destroy(registry);
    }
  }

  @Entity
  @Table(name = "products")
  static class MismatchedProductEntity {
    @Id private UUID id;

    @Column(name = "column_not_in_flyway")
    private String missingColumn;
  }
}
