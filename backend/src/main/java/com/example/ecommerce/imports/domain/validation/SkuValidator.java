package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvValidationContext;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.domain.RawCsvRow;
import jakarta.validation.Validator;
import java.util.List;

public final class SkuValidator implements CsvRowRule {
  private final Validator validator;

  public SkuValidator(Validator validator) {
    this.validator = validator;
  }

  @Override
  public List<ImportError> validate(RawCsvRow row, CsvValidationContext context) {
    return BeanFieldValidation.errors(validator, row, "sku");
  }
}
