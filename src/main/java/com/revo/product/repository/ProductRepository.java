package com.revo.product.repository;

import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.List;
public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    @Query("select p from Product p join fetch p.seller join fetch p.category where p.id = :id")
    Optional<Product> findWithDetailsById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"seller", "category"})
    Page<Product> findBySeller_Id(UUID sellerId, Pageable pageable);

    @EntityGraph(attributePaths = {"seller", "category"})
    Page<Product> findBySeller_IdAndStatus(UUID sellerId, ProductStatus status, Pageable pageable);

    long countBySeller_IdAndStatus(UUID sellerId, ProductStatus status);

    /** Listings in the given categories come first; everything else follows, newest first. */
    @Query(value = """
            select p from Product p
              join fetch p.seller
              join fetch p.category
            where p.status = com.revo.product.entity.ProductStatus.AVAILABLE
              and p.seller.id <> :userId
            order by case when p.category.id in :categoryIds then 0 else 1 end,
                     p.createdAt desc, p.id asc
            """,
            countQuery = """
            select count(p) from Product p
            where p.status = com.revo.product.entity.ProductStatus.AVAILABLE
              and p.seller.id <> :userId
            """)
    Page<Product> findRecommended(@Param("userId") UUID userId,
                                  @Param("categoryIds") Collection<UUID> categoryIds,
                                  Pageable pageable);

    long countByStatus(ProductStatus status);

    List<Product> findTop5ByOrderByCreatedAtDesc();

    @Query("select p.id from Product p where p.seller.id = :sellerId and p.status = :status order by p.id")
    List<UUID> findIdsBySellerAndStatus(@Param("sellerId") UUID sellerId, @Param("status") ProductStatus status);
}