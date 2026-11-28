package com.example.ecommerce.product.infrastructure.persistence;

import com.example.ecommerce.product.api.Product;
import com.example.ecommerce.product.api.ProductCatalog.CatalogProduct;
import com.example.ecommerce.product.api.ProductCatalog.ImportedProduct;
import com.example.ecommerce.product.api.ProductInput;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ProductPersistenceAdapter {
  private final ProductJpaRepository products;

  public ProductPersistenceAdapter(ProductJpaRepository products) {
    this.products = products;
  }

  @Transactional(readOnly = true)
  public List<Product> search(String query, int page, int size) {
    String pattern = escapeSearchPattern(query.strip());
    return products
        .searchActive(pattern, PageRequest.of(page, size))
        .map(this::toProduct)
        .getContent();
  }

  @Transactional(readOnly = true)
  public long count(String query) {
    String pattern = escapeSearchPattern(query.strip());
    return products.searchActive(pattern, PageRequest.of(0, 1)).getTotalElements();
  }

  @Transactional(readOnly = true)
  public Optional<Product> find(UUID id) {
    return products.findById(id).filter(product -> !product.deleted()).map(this::toProduct);
  }

  @Transactional
  public void insert(UUID id, ProductInput values) {
    products.saveAndFlush(ProductEntity.create(id, values));
  }

  @Transactional
  public int update(UUID id, ProductInput values) {
    return products.updateIfVersionMatches(
        id,
        values.name().trim(),
        values.sku().trim(),
        values.description(),
        values.category(),
        values.price(),
        values.stock(),
        values.weightKg(),
        values.version());
  }

  @Transactional
  public int delete(UUID id) {
    Optional<ProductEntity> product =
        products.findById(id).filter(candidate -> !candidate.deleted());
    if (product.isEmpty()) {
      return 0;
    }
    product.get().softDelete();
    return 1;
  }

  @Transactional(readOnly = true)
  public Set<String> findReservedSkus(Collection<String> skus) {
    if (skus.isEmpty()) {
      return Set.of();
    }
    Set<String> reserved = new HashSet<>();
    List<String> values = new ArrayList<>(skus);
    for (int start = 0; start < values.size(); start += 500) {
      List<String> batch = values.subList(start, Math.min(start + 500, values.size()));
      reserved.addAll(products.findReservedSkus(batch));
    }
    return reserved;
  }

  @Transactional
  public void createImportedBatch(List<ImportedProduct> batch) {
    List<ProductEntity> entities = new ArrayList<>(batch.size());
    for (ImportedProduct imported : batch) {
      entities.add(ProductEntity.imported(UUID.randomUUID(), imported));
    }
    products.saveAll(entities);
  }

  @Transactional
  public List<CatalogProduct> lockProductsForCheckout(List<UUID> sortedIds) {
    List<CatalogProduct> locked = new ArrayList<>(sortedIds.size());
    for (UUID id : sortedIds) {
      products.findForCheckout(id).ifPresent(product -> locked.add(toCatalogProduct(product)));
    }
    return locked;
  }

  @Transactional
  public void decrementStock(Map<UUID, Integer> quantities) {
    for (Map.Entry<UUID, Integer> entry : quantities.entrySet()) {
      products
          .findById(entry.getKey())
          .ifPresent(product -> product.decrementStock(entry.getValue()));
    }
  }

  private Product toProduct(ProductEntity product) {
    return new Product(
        product.id(),
        product.name(),
        product.sku(),
        product.description(),
        product.category(),
        product.price(),
        product.stock(),
        product.weightKg(),
        product.version());
  }

  private CatalogProduct toCatalogProduct(ProductEntity product) {
    return new CatalogProduct(
        product.id(),
        product.name(),
        product.sku(),
        product.price(),
        product.stock(),
        product.deleted());
  }

  private String escapeSearchPattern(String query) {
    return query.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
