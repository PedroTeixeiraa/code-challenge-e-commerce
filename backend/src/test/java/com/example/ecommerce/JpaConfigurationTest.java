package com.example.ecommerce;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

class JpaConfigurationTest {
  @Test
  void hibernateUsesValidationOnlyForTheFlywaySchema() throws IOException {
    PropertySource<?> applicationProperties =
        new YamlPropertySourceLoader()
            .load("application", new ClassPathResource("application.yml"))
            .getFirst();

    assertEquals("validate", applicationProperties.getProperty("spring.jpa.hibernate.ddl-auto"));
  }
}
