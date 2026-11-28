package com.example.ecommerce.product.infrastructure.persistence;

import com.example.ecommerce.product.api.ProductCatalog.ImportedProduct;
import com.example.ecommerce.product.api.ProductInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "products")
public class ProductEntity {
  @Id private UUID id;

  @Column(nullable = false, length = 200)
  private String name;

  @Column(nullable = false, length = 100, unique = true)
  private String sku;

  @Column(columnDefinition = "text")
  private String description;

  @Column(length = 200)
  private String category;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal price;

  @Column(nullable = false)
  private int stock;

  @Column(name = "weight_kg", precision = 19, scale = 4)
  private BigDecimal weightKg;

  @Column(nullable = false)
  private boolean deleted;

  @Version
  @Column(nullable = false)
  private long version;

  protected ProductEntity() {}

  public static ProductEntity create(UUID id, ProductInput values) {
    ProductEntity product = new ProductEntity();
    product.id = id;
    product.apply(values);
    return product;
  }

  public static ProductEntity imported(UUID id, ImportedProduct imported) {
    ProductEntity product = new ProductEntity();
    product.id = id;
    product.name = imported.name();
    product.sku = imported.sku();
    product.description = imported.description();
    product.category = imported.category();
    product.price = imported.price();
    product.stock = imported.stock();
    product.weightKg = imported.weight();
    return product;
  }

  public void apply(ProductInput values) {
    name = values.name().trim();
    sku = values.sku().trim();
    description = values.description();
    category = values.category();
    price = values.price();
    stock = values.stock();
    weightKg = values.weightKg();
  }

  public void softDelete() {
    deleted = true;
  }

  public void decrementStock(int quantity) {
    stock -= quantity;
  }

  public UUID id() {
    return id;
  }

  public String name() {
    return name;
  }

  public String sku() {
    return sku;
  }

  public String description() {
    return description;
  }

  public String category() {
    return category;
  }

  public BigDecimal price() {
    return price;
  }

  public int stock() {
    return stock;
  }

  public BigDecimal weightKg() {
    return weightKg;
  }

  public boolean deleted() {
    return deleted;
  }

  public long version() {
    return version;
  }
}
