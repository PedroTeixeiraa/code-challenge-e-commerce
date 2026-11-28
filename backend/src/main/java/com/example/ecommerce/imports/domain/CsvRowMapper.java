package com.example.ecommerce.imports.domain;

import com.example.ecommerce.imports.domain.validation.DecimalParser;
import com.example.ecommerce.imports.domain.validation.StockParser;

public final class CsvRowMapper {
  private final DecimalParser decimals;
  private final StockParser stock;

  public CsvRowMapper(DecimalParser decimals, StockParser stock) {
    this.decimals = decimals;
    this.stock = stock;
  }

  public CsvRow toValidatedRow(RawCsvRow row) {
    return new CsvRow(
        row.line(),
        row.name(),
        row.sku(),
        row.description(),
        row.category(),
        decimals.parse(row.priceText(), 2, false),
        stock.parse(row.stockText()),
        decimals.parse(row.weightText(), 4, true));
  }
}
