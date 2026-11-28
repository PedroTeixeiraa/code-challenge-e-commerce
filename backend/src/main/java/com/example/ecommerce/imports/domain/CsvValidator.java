package com.example.ecommerce.imports.domain;

import com.example.ecommerce.imports.domain.validation.ColumnCountValidator;
import com.example.ecommerce.imports.domain.validation.CsvRowRule;
import com.example.ecommerce.imports.domain.validation.HeaderValidator;
import com.example.ecommerce.imports.domain.validation.RecordLimitValidator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

public final class CsvValidator {
  private final CsvInput input;
  private final HeaderValidator header;
  private final ColumnCountValidator columns;
  private final RecordLimitValidator limit;
  private final List<CsvRowRule> rules;
  private final CsvRowMapper mapper;

  public CsvValidator(
      CsvInput input,
      HeaderValidator header,
      ColumnCountValidator columns,
      RecordLimitValidator limit,
      List<CsvRowRule> rules,
      CsvRowMapper mapper) {
    this.input = input;
    this.header = header;
    this.columns = columns;
    this.limit = limit;
    this.rules = List.copyOf(rules);
    this.mapper = mapper;
  }

  public CsvValidationResult validate(byte[] bytes) {
    List<CsvRow> rows = new ArrayList<>();
    List<ImportError> errors = new ArrayList<>();
    CsvValidationContext context = new CsvValidationContext();
    try (CsvInput.Cursor cursor = input.open(bytes)) {
      errors.addAll(header.validate(cursor.next()));
      if (!errors.isEmpty()) {
        return new CsvValidationResult(rows, errors);
      }
      validateRecords(cursor, context, rows, errors);
    } catch (IOException | UncheckedIOException | IllegalArgumentException error) {
      errors.add(new ImportError(0, null, "file", "Malformed or unreadable CSV"));
    }
    if (rows.isEmpty() && errors.isEmpty()) {
      errors.add(new ImportError(0, null, "file", "CSV contains no products"));
    }
    return new CsvValidationResult(rows, errors);
  }

  private void validateRecords(
      CsvInput.Cursor cursor,
      CsvValidationContext context,
      List<CsvRow> rows,
      List<ImportError> errors)
      throws IOException {
    int count = 0;
    CsvInput.CsvRecord record;
    while ((record = cursor.next()) != null) {
      if (record.isEmpty()) {
        continue;
      }
      List<ImportError> limitErrors = limit.validate(++count, record.line());
      if (!limitErrors.isEmpty()) {
        errors.addAll(limitErrors);
        break;
      }
      List<ImportError> columnErrors = columns.validate(record);
      if (!columnErrors.isEmpty()) {
        errors.addAll(columnErrors);
        continue;
      }
      RawCsvRow row = RawCsvRow.from(record);
      int previousErrorCount = errors.size();
      for (CsvRowRule rule : rules) {
        errors.addAll(rule.validate(row, context));
      }
      if (previousErrorCount == errors.size()) {
        rows.add(mapper.toValidatedRow(row));
      }
    }
  }
}
