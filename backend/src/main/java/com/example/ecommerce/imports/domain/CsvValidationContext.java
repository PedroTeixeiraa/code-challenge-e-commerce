package com.example.ecommerce.imports.domain;

import java.util.HashMap;
import java.util.Map;

public final class CsvValidationContext {
  private final Map<String, Long> firstSkuLines = new HashMap<>();

  public Long registerSku(String sku, long line) {
    return firstSkuLines.putIfAbsent(sku, line);
  }
}
