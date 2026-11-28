package com.example.ecommerce.product.application;

import com.example.ecommerce.product.api.ProductCatalog;
import com.example.ecommerce.product.infrastructure.persistence.ProductPersistenceAdapter;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductCatalogService implements ProductCatalog {
  private final ProductPersistenceAdapter products;

  public ProductCatalogService(ProductPersistenceAdapter products) {
    this.products = products;
  }

  @Override
  @Transactional(readOnly = true)
  public Set<String> findReservedSkus(Collection<String> skus) {
    return products.findReservedSkus(skus);
  }

  @Override
  @Transactional
  public void createImportedBatch(List<ImportedProduct> batch) {
    products.createImportedBatch(batch);
  }

  @Override
  @Transactional
  public List<CatalogProduct> lockProductsForCheckout(List<UUID> sortedIds) {
    return products.lockProductsForCheckout(sortedIds);
  }

  @Override
  @Transactional
  public void decrementStock(Map<UUID, Integer> quantities) {
    products.decrementStock(quantities);
  }
}
