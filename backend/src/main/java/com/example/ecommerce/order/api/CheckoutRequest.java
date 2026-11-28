package com.example.ecommerce.order.api;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CheckoutRequest(
    @ArraySchema(
            arraySchema = @Schema(description = "One to 100 distinct product items."),
            minItems = 1,
            maxItems = 100,
            uniqueItems = true,
            schema = @Schema(implementation = Item.class))
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        List<Item> items) {
  public record Item(
      @Schema(
              description = "Active catalog product UUID.",
              requiredMode = Schema.RequiredMode.REQUIRED)
          UUID productId,
      @Schema(
              description = "Positive integer quantity.",
              minimum = "1",
              requiredMode = Schema.RequiredMode.REQUIRED)
          int quantity,
      @Schema(
              description =
                  "Displayed USD unit price, nonnegative with at most two decimal places.",
              minimum = "0",
              requiredMode = Schema.RequiredMode.REQUIRED)
          BigDecimal unitPrice) {}
}
