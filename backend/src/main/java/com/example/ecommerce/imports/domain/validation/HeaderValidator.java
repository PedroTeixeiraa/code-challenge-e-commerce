package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvInput.CsvRecord;
import com.example.ecommerce.imports.domain.ImportError;
import java.util.List;

public final class HeaderValidator {
  public static final List<String> HEADERS =
      List.of("name", "sku", "description", "category", "price", "stock", "weight_kg");

  public List<ImportError> validate(CsvRecord header) {
    if (header == null) {
      return List.of(new ImportError(1, null, "file", "CSV header is missing"));
    }
    if (!header.values().equals(HEADERS)) {
      return List.of(
          new ImportError(1, null, "file", "Expected header: " + String.join(",", HEADERS)));
    }
    return List.of();
  }
}
