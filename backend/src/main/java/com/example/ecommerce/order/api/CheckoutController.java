package com.example.ecommerce.order.api;

import com.example.ecommerce.order.api.CheckoutErrors.ErrorResponse;
import com.example.ecommerce.order.application.CheckoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Checkout", description = "Transactional order placement and stock reservation")
public class CheckoutController {
  private final CheckoutService service;

  public CheckoutController(CheckoutService service) {
    this.service = service;
  }

  @PostMapping
  @Operation(
      summary = "Place an order",
      description =
          "Validates current prices and stock, then creates the order and deducts inventory atomically. Reusing an idempotency key with the same cart returns the original order.",
      parameters =
          @Parameter(
              name = "Idempotency-Key",
              in = ParameterIn.HEADER,
              required = true,
              description = "Client-generated UUID reused for retries of the same cart."))
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Order placed or idempotent result returned"),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid cart or idempotency key",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Price, stock, product, or idempotency conflict",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  public Order checkout(
      @RequestHeader("Idempotency-Key") UUID key, @RequestBody CheckoutRequest request) {
    return service.checkout(key, request);
  }
}
