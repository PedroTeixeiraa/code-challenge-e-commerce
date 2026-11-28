package com.example.ecommerce.product;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.product.api.ProductInput;
import com.example.ecommerce.product.domain.ProductDraft;
import com.example.ecommerce.product.domain.ProductRules;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductRulesTest {
  @Test
  void rejectsBlankNameAndNegativeStock() {
    var product = new ProductInput(" ", "SKU-1", null, null, new BigDecimal("4.99"), -1, null);

    var errors = ProductRules.validate(draft(product));

    assertTrue(errors.containsKey("name"));
    assertTrue(errors.containsKey("stock"));
  }

  @Test
  void acceptsZeroPriceAndStockWithOptionalFieldsOmitted() {
    var product = new ProductInput("Sample", "SKU-1", null, null, BigDecimal.ZERO, 0, null);

    assertTrue(ProductRules.validate(draft(product)).isEmpty());
  }

  @Test
  void rejectsPriceWithMoreThanTwoFractionalDigits() {
    var product = new ProductInput("Sample", "SKU-1", null, null, new BigDecimal("1.234"), 1, null);

    assertTrue(ProductRules.validate(draft(product)).containsKey("price"));
  }

  @Test
  void rejectsNegativePriceAndWeight() {
    var product =
        new ProductInput(
            "Sample", "SKU-1", null, null, new BigDecimal("-0.01"), 1, new BigDecimal("-0.1"));

    var errors = ProductRules.validate(draft(product));

    assertTrue(errors.containsKey("price"));
    assertTrue(errors.containsKey("weightKg"));
  }

  @Test
  void acceptsFourDecimalPlacesForWeight() {
    var product =
        new ProductInput(
            "Sample", "SKU-1", null, null, new BigDecimal("1.00"), 1, new BigDecimal("0.0001"));

    assertFalse(ProductRules.validate(draft(product)).containsKey("weightKg"));
  }

  private static ProductDraft draft(ProductInput p) {
    return new ProductDraft(p.name(), p.sku(), p.category(), p.price(), p.stock(), p.weightKg());
  }
}
