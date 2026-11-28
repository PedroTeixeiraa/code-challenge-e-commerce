package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvValidationContext;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.domain.RawCsvRow;
import java.util.List;

public final class PriceValidator implements CsvRowRule {
  private final DecimalParser parser;

  public PriceValidator(DecimalParser parser) {
    this.parser = parser;
  }

  @Override
  public List<ImportError> validate(RawCsvRow row, CsvValidationContext context) {
    try {
      parser.parse(row.priceText(), 2, false);
      return List.of();
    } catch (IllegalArgumentException error) {
      return List.of(new ImportError(row.line(), row.sku(), "price", error.getMessage()));
    }
  }
}
