package com.example.ecommerce.imports.domain;

import java.util.List;

public record CsvValidationResult(List<CsvRow> products, List<ImportError> errors) {
  public CsvValidationResult {
    products = List.copyOf(products);
    errors = List.copyOf(errors);
  }
}
