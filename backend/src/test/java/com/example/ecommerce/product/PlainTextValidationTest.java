package com.example.ecommerce.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.product.api.ProductInput;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlainTextValidationTest {
  private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
  private static final Validator VALIDATOR = FACTORY.getValidator();

  @AfterAll
  static void closeFactory() {
    FACTORY.close();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "<script>alert('xss')</script>",
        "<ScRiPt>alert(1)</ScRiPt>",
        "<img src=x onerror=alert(1)>",
        "<svg onload=alert(1)>",
        "<iframe src=x></iframe>",
        "<!-- hidden -->",
        "&lt;script&gt;alert(1)&lt;/script&gt;",
        "&#x3c;img src=x onerror=alert(1)&#x3e;",
        "<script",
        "<html>text</html>",
        "<b>formatted</b>",
        "<!DOCTYPE html>"
      })
  void rejectsMarkupInEveryProductTextField(String text) {
    ProductInput input = new ProductInput(text, text, text, text, BigDecimal.ONE, 1, null);
    List<String> fields =
        VALIDATOR.validate(input).stream()
            .map(violation -> violation.getPropertyPath().toString())
            .sorted()
            .toList();
    assertEquals(List.of("category", "description", "name", "sku"), fields);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "O'Brien",
        "'); DROP TABLE products; --",
        "2 < 5 & 8 > 3",
        "Ação e café ☕",
        "Rock &amp; roll",
        "javascript:alert(1)",
        "Less than <",
        "price <= 10",
        "R&D; supplies",
        "Use &unknown; here",
        "  text\r\n next  ",
        "plain text"
      })
  void preservesOrdinaryTextAndSqlLookingData(String text) {
    ProductInput input = new ProductInput(text, "SAFE", text, text, BigDecimal.ONE, 1, null);
    assertTrue(VALIDATOR.validate(input).isEmpty());
  }

  @Test
  void rejectsIncompleteMarkupAfterManyLiteralComparisons() {
    String text = "< ".repeat(100) + "<script";
    ProductInput input = new ProductInput("Safe", "SKU", text, null, BigDecimal.ONE, 1, null);
    assertEquals(1, VALIDATOR.validate(input).size());
  }
}
