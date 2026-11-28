package com.example.ecommerce.product.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {
  @Query(
      """
      select product
      from ProductEntity product
      where product.deleted = false
        and (
            :pattern = ''
            or lower(product.name) like lower(concat('%', :pattern, '%')) escape '!'
            or lower(product.sku) like lower(concat('%', :pattern, '%')) escape '!'
            or lower(product.category) like lower(concat('%', :pattern, '%')) escape '!'
        )
      order by lower(product.name), product.id
      """)
  Page<ProductEntity> searchActive(@Param("pattern") String pattern, Pageable pageable);

  @Query("select product.sku from ProductEntity product where product.sku in :skus")
  List<String> findReservedSkus(@Param("skus") Collection<String> skus);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select product from ProductEntity product where product.id = :id")
  Optional<ProductEntity> findForCheckout(@Param("id") UUID id);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      update ProductEntity product
      set product.name = :name,
          product.sku = :sku,
          product.description = :description,
          product.category = :category,
          product.price = :price,
          product.stock = :stock,
          product.weightKg = :weightKg,
          product.version = product.version + 1
      where product.id = :id
        and product.deleted = false
        and product.version = :version
      """)
  int updateIfVersionMatches(
      @Param("id") UUID id,
      @Param("name") String name,
      @Param("sku") String sku,
      @Param("description") String description,
      @Param("category") String category,
      @Param("price") java.math.BigDecimal price,
      @Param("stock") Integer stock,
      @Param("weightKg") java.math.BigDecimal weightKg,
      @Param("version") Long version);
}
