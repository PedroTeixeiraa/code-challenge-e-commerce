package com.example.ecommerce;

import com.example.ecommerce.order.api.CheckoutErrors;
import com.example.ecommerce.order.api.CheckoutErrors.ErrorResponse;
import com.example.ecommerce.product.api.ApiMessage;
import com.example.ecommerce.product.api.ProductErrors;
import com.example.ecommerce.product.api.ProductValidationError;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
  @ExceptionHandler(CheckoutErrors.Conflict.class)
  public ResponseEntity<ErrorResponse> checkoutConflict(CheckoutErrors.Conflict error) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ErrorResponse(error.code(), error.getMessage(), error.items()));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<?> invalidRequest(IllegalArgumentException error) {
    return ResponseEntity.badRequest().body(new ApiMessage(error.getMessage()));
  }

  @ExceptionHandler(CheckoutErrors.Invalid.class)
  public ResponseEntity<ErrorResponse> invalidCheckout(CheckoutErrors.Invalid error) {
    return ResponseEntity.badRequest()
        .body(new ErrorResponse("INVALID_CHECKOUT", error.getMessage(), List.of()));
  }

  @ExceptionHandler(NoSuchElementException.class)
  public ResponseEntity<ApiMessage> notFound(NoSuchElementException error) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiMessage(error.getMessage()));
  }

  @ExceptionHandler(ProductErrors.Invalid.class)
  public ResponseEntity<ProductValidationError> invalidProduct(ProductErrors.Invalid error) {
    return ResponseEntity.badRequest()
        .body(new ProductValidationError("Invalid product", error.errors()));
  }

  @ExceptionHandler(ProductErrors.Conflict.class)
  public ResponseEntity<ApiMessage> productConflict(ProductErrors.Conflict error) {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiMessage(error.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProductValidationError> beanValidation(
      MethodArgumentNotValidException error) {
    Map<String, String> errors =
        error.getBindingResult().getFieldErrors().stream()
            .collect(
                Collectors.toMap(
                    field -> field.getField(),
                    field ->
                        field.getDefaultMessage() == null
                            ? "Invalid value"
                            : field.getDefaultMessage(),
                    (first, ignored) -> first,
                    java.util.LinkedHashMap::new));
    return ResponseEntity.badRequest().body(new ProductValidationError("Invalid product", errors));
  }
}
