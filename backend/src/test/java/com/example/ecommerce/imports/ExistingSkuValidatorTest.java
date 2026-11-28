package com.example.ecommerce.imports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.ecommerce.imports.application.ExistingSkuValidator;
import com.example.ecommerce.imports.domain.CsvRow;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.product.api.ProductCatalog;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ExistingSkuValidatorTest {
  @Test
  void reportsReservedSkusWithTheirOriginalLinesAcrossBatches() {
    ProductCatalog catalog = mock(ProductCatalog.class);
    when(catalog.findReservedSkus(anyCollection()))
        .thenAnswer(invocation -> {
          java.util.Collection<String> skus = invocation.getArgument(0);
          assertTrue(skus.size() <= 500);
          return skus.contains("RESERVED") ? Set.of("RESERVED") : Set.of();
        });
    List<CsvRow> rows = new ArrayList<>();
    for (int index = 0; index < 501; index++) {
      String sku = index == 500 ? "RESERVED" : "SKU-" + index;
      rows.add(new CsvRow(index + 2, "Item", sku, null, null, BigDecimal.ONE, 1, null));
    }
    assertEquals(
        List.of(new ImportError(502, "RESERVED", "sku", "SKU already exists")),
        new ExistingSkuValidator(catalog).validate(rows));
  }
}
