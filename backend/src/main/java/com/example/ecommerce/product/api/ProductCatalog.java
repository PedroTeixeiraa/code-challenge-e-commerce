package com.example.ecommerce.product.api;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface ProductCatalog {
  Set<String> findReservedSkus(Collection<String> skus);

  void createImportedBatch(List<ImportedProduct> products);

  List<CatalogProduct> lockProductsForCheckout(List<UUID> sortedIds);

  void decrementStock(Map<UUID, Integer> quantities);

  record ImportedProduct(
      String name,
      String sku,
      String description,
      String category,
      BigDecimal price,
      int stock,
      BigDecimal weight) {}

  record CatalogProduct(
      UUID id, String name, String sku, BigDecimal price, int stock, boolean deleted) {}
}
