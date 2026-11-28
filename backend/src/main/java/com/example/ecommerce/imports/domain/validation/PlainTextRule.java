package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvValidationContext;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.domain.RawCsvRow;
import com.example.ecommerce.product.api.PlainTextValidator;
import java.util.ArrayList;
import java.util.List;

public final class PlainTextRule implements CsvRowRule {
  @Override
  public List<ImportError> validate(RawCsvRow row, CsvValidationContext context) {
    List<ImportError> errors = new ArrayList<>();
    validateField(row, "name", row.name(), errors);
    validateField(row, "sku", row.sku(), errors);
    validateField(row, "description", row.description(), errors);
    validateField(row, "category", row.category(), errors);
    return errors;
  }

  private void validateField(RawCsvRow row, String field, String value, List<ImportError> errors) {
    if (!PlainTextValidator.isPlainText(value)) {
      errors.add(new ImportError(row.line(), row.sku(), field, PlainTextValidator.MESSAGE));
    }
  }
}
