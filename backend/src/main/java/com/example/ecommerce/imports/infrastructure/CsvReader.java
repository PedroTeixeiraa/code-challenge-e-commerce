package com.example.ecommerce.imports.infrastructure;

import com.example.ecommerce.imports.domain.CsvInput;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

public final class CsvReader implements CsvInput {
  @Override
  public Cursor open(byte[] bytes) throws IOException {
    Reader reader =
        new InputStreamReader(
            new ByteArrayInputStream(bytes),
            StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT));
    try {
      CSVParser parser =
          CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).build().parse(reader);
      return new ParserCursor(parser);
    } catch (IOException | RuntimeException error) {
      reader.close();
      throw error;
    }
  }

  private static final class ParserCursor implements Cursor {
    private final CSVParser parser;
    private final Iterator<CSVRecord> records;

    private ParserCursor(CSVParser parser) {
      this.parser = parser;
      this.records = parser.iterator();
    }

    @Override
    public CsvRecord next() {
      long startLine = parser.getCurrentLineNumber() + 1;
      if (!records.hasNext()) {
        return null;
      }
      CSVRecord record = records.next();
      List<String> values = new ArrayList<>(record.size());
      record.forEach(values::add);
      return new CsvRecord(startLine, values);
    }

    @Override
    public void close() throws IOException {
      parser.close();
    }
  }
}
