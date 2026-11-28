package com.example.ecommerce.imports.domain.validation;

import java.util.regex.Pattern;

public final class StockParser {
  public static final String MESSAGE = "Stock must be a nonnegative integer";
  private static final Pattern INTEGER = Pattern.compile("[0-9]+");

  public int parse(String text) {
    if (!INTEGER.matcher(text).matches()) {
      throw new IllegalArgumentException(MESSAGE);
    }
    try {
      return Integer.parseInt(text);
    } catch (NumberFormatException error) {
      throw new IllegalArgumentException(MESSAGE, error);
    }
  }
}
