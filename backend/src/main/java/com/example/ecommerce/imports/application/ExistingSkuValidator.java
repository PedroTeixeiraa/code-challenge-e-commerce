package com.example.ecommerce.imports.application;

import com.example.ecommerce.imports.domain.CsvRow;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.product.api.ProductCatalog;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class ExistingSkuValidator {
  private static final int LOOKUP_BATCH_SIZE = 500;
  private final ProductCatalog products;

  public ExistingSkuValidator(ProductCatalog products) {
    this.products = products;
  }

  public List<ImportError> validate(List<CsvRow> rows) {
    Set<String> reserved = new HashSet<>();
    for (int start = 0; start < rows.size(); start += LOOKUP_BATCH_SIZE) {
      List<CsvRow> batch = rows.subList(start, Math.min(start + LOOKUP_BATCH_SIZE, rows.size()));
      reserved.addAll(products.findReservedSkus(batch.stream().map(CsvRow::sku).toList()));
    }
    List<ImportError> errors = new ArrayList<>();
    for (CsvRow row : rows) {
      if (reserved.contains(row.sku())) {
        errors.add(new ImportError(row.line(), row.sku(), "sku", "SKU already exists"));
      }
    }
    return errors;
  }
}
