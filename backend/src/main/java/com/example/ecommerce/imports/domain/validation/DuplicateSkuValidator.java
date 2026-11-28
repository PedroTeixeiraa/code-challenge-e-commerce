package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvValidationContext;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.domain.RawCsvRow;
import java.util.List;

public final class DuplicateSkuValidator implements CsvRowRule {
  @Override
  public List<ImportError> validate(RawCsvRow row, CsvValidationContext context) {
    if (row.sku().isEmpty()) {
      return List.of();
    }
    Long original = context.registerSku(row.sku(), row.line());
    if (original == null) {
      return List.of();
    }
    return List.of(
        new ImportError(
            row.line(), row.sku(), "sku", "Duplicate SKU; first appears on record " + original));
  }
}
