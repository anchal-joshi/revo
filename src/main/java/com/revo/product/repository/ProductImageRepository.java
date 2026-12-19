package com.revo.product.repository;

import com.revo.product.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductImageRepository extends JpaRepository<ProductImage, UUID> {

    List<ProductImage> findByProduct_IdOrderByDisplayOrderAsc(UUID productId);

    Optional<ProductImage> findByIdAndProduct_Id(UUID id, UUID productId);

    List<ProductImage> findByProduct_IdInOrderByDisplayOrderAsc(Collection<UUID> productIds);
}