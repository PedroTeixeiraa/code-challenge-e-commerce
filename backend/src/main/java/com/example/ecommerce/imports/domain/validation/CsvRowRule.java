package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvValidationContext;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.domain.RawCsvRow;
import java.util.List;

public interface CsvRowRule {
  List<ImportError> validate(RawCsvRow row, CsvValidationContext context);
}
