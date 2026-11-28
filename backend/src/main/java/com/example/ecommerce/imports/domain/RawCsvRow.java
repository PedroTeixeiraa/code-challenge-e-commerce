package com.example.ecommerce.imports.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RawCsvRow(
    long line,
    @NotBlank(message = "Name is required and must be at most 200 characters")
        @Size(max = 200, message = "Name is required and must be at most 200 characters")
        String name,
    @NotBlank(message = "SKU is required and must be at most 100 characters")
        @Size(max = 100, message = "SKU is required and must be at most 100 characters")
        String sku,
    String description,
    @Size(max = 200, message = "Category must be at most 200 characters") String category,
    String priceText,
    String stockText,
    String weightText) {

  public static RawCsvRow from(CsvInput.CsvRecord record) {
    List<String> values = record.values();
    return new RawCsvRow(
        record.line(),
        values.get(0).trim(),
        values.get(1).trim(),
        optional(values.get(2)),
        optional(values.get(3)),
        values.get(4).trim(),
        values.get(5).trim(),
        values.get(6).trim());
  }

  private static String optional(String value) {
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
