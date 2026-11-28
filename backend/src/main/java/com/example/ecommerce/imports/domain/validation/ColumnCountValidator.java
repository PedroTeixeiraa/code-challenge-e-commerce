package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.CsvInput.CsvRecord;
import com.example.ecommerce.imports.domain.ImportError;
import java.util.List;

public final class ColumnCountValidator {
  public List<ImportError> validate(CsvRecord record) {
    if (record.values().size() != HeaderValidator.HEADERS.size()) {
      return List.of(new ImportError(record.line(), null, "file", "Expected seven fields"));
    }
    return List.of();
  }
}
