package com.example.ecommerce.product.api;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;

public final class PlainTextValidator implements ConstraintValidator<PlainText, String> {
  public static final String MESSAGE = "HTML markup is not allowed; use plain text";

  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    return isPlainText(value);
  }

  public static boolean isPlainText(String value) {
    if (value == null || value.isEmpty()) {
      return true;
    }
    return containsOnlyText(value) && containsOnlyText(Parser.unescapeEntities(value, false));
  }

  private static boolean containsOnlyText(String value) {
    Document document = Parser.parseBodyFragment(value, "");
    StringBuilder parsedText = new StringBuilder();
    for (Node node : document.body().childNodes()) {
      if (!(node instanceof TextNode text)) {
        return false;
      }
      parsedText.append(text.getWholeText());
    }
    return parsedText.toString().equals(Parser.unescapeEntities(value, false));
  }
}
