package com.example.ecommerce.imports.domain;

import java.io.IOException;
import java.util.List;

public interface CsvInput {
  Cursor open(byte[] bytes) throws IOException;

  interface Cursor extends AutoCloseable {
    CsvRecord next() throws IOException;

    @Override
    void close() throws IOException;
  }

  record CsvRecord(long line, List<String> values) {
    public CsvRecord {
      values = List.copyOf(values);
    }

    public boolean isEmpty() {
      for (String value : values) {
        if (!value.trim().isEmpty()) {
          return false;
        }
      }
      return true;
    }
  }
}
