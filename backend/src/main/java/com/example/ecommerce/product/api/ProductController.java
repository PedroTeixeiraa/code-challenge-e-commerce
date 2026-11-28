package com.example.ecommerce.product.api;

import com.example.ecommerce.product.application.ProductApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Products", description = "Product catalog administration and search")
public class ProductController {
  private final ProductApplicationService products;

  public ProductController(ProductApplicationService products) {
    this.products = products;
  }

  @GetMapping
  @Operation(summary = "Search active products")
  public ProductPage list(
      @RequestParam(defaultValue = "") String query,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return products.search(query, page, size);
  }

  @GetMapping("/{id}")
  @Operation(summary = "Get an active product")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Product found",
        content = @Content(schema = @Schema(implementation = Product.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Product not found",
        content = @Content(schema = @Schema(implementation = ApiMessage.class)))
  })
  public Product get(@PathVariable UUID id) {
    return products.get(id);
  }

  @PostMapping
  @Operation(summary = "Create a product")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Product created",
        content = @Content(schema = @Schema(implementation = Product.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Product validation failed",
        content = @Content(schema = @Schema(implementation = ProductValidationError.class))),
    @ApiResponse(
        responseCode = "409",
        description = "SKU is already reserved",
        content = @Content(schema = @Schema(implementation = ApiMessage.class)))
  })
  public ResponseEntity<Product> create(@Valid @RequestBody ProductInput input) {
    return ResponseEntity.status(HttpStatus.CREATED).body(products.create(input));
  }

  @PutMapping("/{id}")
  @Operation(summary = "Update a product using its current version")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Product updated",
        content = @Content(schema = @Schema(implementation = Product.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Product validation failed",
        content = @Content(schema = @Schema(implementation = ProductValidationError.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Product not found",
        content = @Content(schema = @Schema(implementation = ApiMessage.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Product conflict",
        content = @Content(schema = @Schema(implementation = ApiMessage.class)))
  })
  public Product update(@PathVariable UUID id, @Valid @RequestBody ProductInput input) {
    return products.update(id, input);
  }

  @DeleteMapping("/{id}")
  @Operation(summary = "Soft-delete a product")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Product removed", content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "Product not found",
        content = @Content(schema = @Schema(implementation = ApiMessage.class)))
  })
  public ResponseEntity<Void> delete(@PathVariable UUID id) {
    products.delete(id);
    return ResponseEntity.noContent().build();
  }
}
