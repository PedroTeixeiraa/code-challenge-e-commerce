package com.example.ecommerce.imports.domain.validation;

import com.example.ecommerce.imports.domain.ImportError;
import java.util.List;

public final class RecordLimitValidator {
  private static final int MAX_RECORDS = 10000;

  public List<ImportError> validate(int count, long line) {
    if (count > MAX_RECORDS) {
      return List.of(new ImportError(line, null, "file", "Maximum 10000 nonempty records"));
    }
    return List.of();
  }
}
