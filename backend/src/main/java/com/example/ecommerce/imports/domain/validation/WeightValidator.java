package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvValidationContext;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.domain.RawCsvRow;
import java.util.List;

public final class WeightValidator implements CsvRowRule {
  private final DecimalParser parser;

  public WeightValidator(DecimalParser parser) {
    this.parser = parser;
  }

  @Override
  public List<ImportError> validate(RawCsvRow row, CsvValidationContext context) {
    try {
      parser.parse(row.weightText(), 4, true);
      return List.of();
    } catch (IllegalArgumentException error) {
      return List.of(new ImportError(row.line(), row.sku(), "weight_kg", error.getMessage()));
    }
  }
}
