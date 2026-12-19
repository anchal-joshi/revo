package com.revo.purchase.repository;

import com.revo.purchase.entity.PurchaseRequest;
import com.revo.purchase.entity.PurchaseRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface PurchaseRequestRepository extends JpaRepository<PurchaseRequest, UUID> {

    boolean existsByProduct_IdAndBuyer_IdAndStatusIn(UUID productId, UUID buyerId,
                                                     Collection<PurchaseRequestStatus> statuses);

    @Query("""
            select r from PurchaseRequest r
              join fetch r.product p
              join fetch p.seller
              join fetch r.buyer
            where r.id = :id
            """)
    Optional<PurchaseRequest> findWithDetailsById(@Param("id") UUID id);

    // ---------- Buyer side: requests I submitted ----------

    @EntityGraph(attributePaths = {"product", "buyer"})
    Page<PurchaseRequest> findByBuyer_Id(UUID buyerId, Pageable pageable);

    @EntityGraph(attributePaths = {"product", "buyer"})
    Page<PurchaseRequest> findByBuyer_IdAndStatus(UUID buyerId, PurchaseRequestStatus status, Pageable pageable);

    // ---------- Seller side: requests on my listings ----------

    @EntityGraph(attributePaths = {"product", "buyer"})
    Page<PurchaseRequest> findByProduct_Seller_Id(UUID sellerId, Pageable pageable);

    @EntityGraph(attributePaths = {"product", "buyer"})
    Page<PurchaseRequest> findByProduct_Seller_IdAndStatus(UUID sellerId, PurchaseRequestStatus status,
                                                           Pageable pageable);

    // ---------- Applicant list for one listing ----------

    /** Applicants from the listing's district first, then the rest; newest first within each group. */
    @Query(value = """
            select r from PurchaseRequest r
              join fetch r.buyer b
            where r.product.id = :productId
              and (:district = '' or lower(b.district) = :district)
            order by case when lower(b.district) = :productDistrict then 0 else 1 end,
                     r.createdAt desc, r.id asc
            """,
            countQuery = """
            select count(r) from PurchaseRequest r
            where r.product.id = :productId
              and (:district = '' or lower(r.buyer.district) = :district)
            """)
    Page<PurchaseRequest> findApplicantsLocationFirst(@Param("productId") UUID productId,
                                                      @Param("district") String district,
                                                      @Param("productDistrict") String productDistrict,
                                                      Pageable pageable);

    @Query(value = """
            select r from PurchaseRequest r
              join fetch r.buyer b
            where r.product.id = :productId
              and (:district = '' or lower(b.district) = :district)
            order by r.createdAt desc, r.id asc
            """,
            countQuery = """
            select count(r) from PurchaseRequest r
            where r.product.id = :productId
              and (:district = '' or lower(r.buyer.district) = :district)
            """)
    Page<PurchaseRequest> findApplicantsNewest(@Param("productId") UUID productId,

                                               @Param("district") String district,
                                               Pageable pageable);

    boolean existsByProduct_IdAndStatus(UUID productId, PurchaseRequestStatus status);

    @Query("select r.product.id from PurchaseRequest r where r.id = :id")
    Optional<UUID> findProductIdById(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"buyer"})
    List<PurchaseRequest> findByProduct_IdAndStatus(UUID productId, PurchaseRequestStatus status);

    @EntityGraph(attributePaths = {"buyer"})
    List<PurchaseRequest> findByProduct_IdAndStatusIn(UUID productId, Collection<PurchaseRequestStatus> statuses);

    @Query("select distinct r.product.id from PurchaseRequest r where r.buyer.id = :buyerId and r.status in :statuses")
    List<UUID> findProductIdsByBuyerAndStatuses(@Param("buyerId") UUID buyerId,
                                                @Param("statuses") Collection<PurchaseRequestStatus> statuses);

    List<PurchaseRequest> findByProduct_IdAndBuyer_IdAndStatusIn(UUID productId, UUID buyerId,
                                                                 Collection<PurchaseRequestStatus> statuses);
}