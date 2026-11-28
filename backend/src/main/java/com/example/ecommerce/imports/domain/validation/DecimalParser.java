package com.example.ecommerce.imports.domain.validation;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class DecimalParser {
  private static final Pattern DECIMAL = Pattern.compile("[0-9]+(\\.[0-9]+)?");
  private static final int DATABASE_PRECISION = 19;

  public BigDecimal parse(String text, int scale, boolean optional) {
    if (optional && text.isEmpty()) {
      return null;
    }
    if (!DECIMAL.matcher(text).matches()) {
      throw new IllegalArgumentException(message(scale));
    }
    BigDecimal value = new BigDecimal(text);
    if (value.scale() > scale || value.precision() - value.scale() > DATABASE_PRECISION - scale) {
      throw new IllegalArgumentException(message(scale));
    }
    return value;
  }

  public String message(int scale) {
    return "Expected nonnegative decimal with at most " + scale + " fractional digits";
  }
}
