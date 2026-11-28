package com.example.ecommerce.product.application;

import com.example.ecommerce.product.api.PlainTextValidator;
import com.example.ecommerce.product.api.Product;
import com.example.ecommerce.product.api.ProductErrors;
import com.example.ecommerce.product.api.ProductInput;
import com.example.ecommerce.product.api.ProductPage;
import com.example.ecommerce.product.domain.ProductDraft;
import com.example.ecommerce.product.domain.ProductRules;
import com.example.ecommerce.product.infrastructure.persistence.ProductPersistenceAdapter;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductApplicationService {
  private final ProductPersistenceAdapter products;

  public ProductApplicationService(ProductPersistenceAdapter products) {
    this.products = products;
  }

  @Transactional(readOnly = true)
  public ProductPage search(String query, int page, int size) {
    if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
      throw new IllegalArgumentException("Invalid pagination parameters");
    }
    String term = query == null ? "" : query;
    long total = products.count(term);
    return new ProductPage(
        products.search(term, page, size), page, size, total, (total + size - 1) / size);
  }

  @Transactional(readOnly = true)
  public Product get(UUID id) {
    return products.find(id).orElseThrow(() -> new NoSuchElementException("Product not found"));
  }

  @Transactional
  public Product create(ProductInput input) {
    validate(input, false);
    UUID id = UUID.randomUUID();
    try {
      products.insert(id, input);
    } catch (DataIntegrityViolationException error) {
      throw new ProductErrors.Conflict("SKU is already reserved");
    }
    return get(id);
  }

  @Transactional
  public Product update(UUID id, ProductInput input) {
    validate(input, true);
    Product current =
        products.find(id).orElseThrow(() -> new NoSuchElementException("Product not found"));
    if (!current.sku().equals(input.sku().trim())) {
      throw new ProductErrors.Conflict("SKU cannot be changed");
    }
    try {
      if (products.update(id, input) == 0) {
        throw new ProductErrors.Conflict("Product changed; reload and try again");
      }
    } catch (DataIntegrityViolationException error) {
      throw new ProductErrors.Conflict("SKU is already reserved");
    }
    return get(id);
  }

  @Transactional
  public void delete(UUID id) {
    if (products.delete(id) == 0) {
      throw new NoSuchElementException("Product not found");
    }
  }

  private static void validatePlainText(String field, String value, Map<String, String> errors) {
    if (!PlainTextValidator.isPlainText(value)) {
      errors.putIfAbsent(field, PlainTextValidator.MESSAGE);
    }
  }

  private static void validate(ProductInput input, boolean updating) {
    Map<String, String> errors =
        ProductRules.validate(
            new ProductDraft(
                input.name(),
                input.sku(),
                input.category(),
                input.price(),
                input.stock(),
                input.weightKg()));
    validatePlainText("name", input.name(), errors);
    validatePlainText("sku", input.sku(), errors);
    validatePlainText("description", input.description(), errors);
    validatePlainText("category", input.category(), errors);
    if (updating && (input.version() == null || input.version() < 0)) {
      errors.put("version", "The current product version is required");
    }
    if (!errors.isEmpty()) {
      throw new ProductErrors.Invalid(errors);
    }
  }
}
