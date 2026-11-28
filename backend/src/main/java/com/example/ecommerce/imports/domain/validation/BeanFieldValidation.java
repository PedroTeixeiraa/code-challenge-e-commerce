package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.domain.RawCsvRow;
import jakarta.validation.Validator;
import java.util.List;

final class BeanFieldValidation {
  private BeanFieldValidation() {}

  static List<ImportError> errors(Validator validator, RawCsvRow row, String field) {
    return validator.validateProperty(row, field).stream()
        .map(violation -> violation.getMessage())
        .distinct()
        .map(message -> new ImportError(row.line(), row.sku(), field, message))
        .toList();
  }
}
