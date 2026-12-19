package com.revo.report.repository;

import com.revo.report.entity.Report;
import com.revo.report.entity.ReportStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import java.util.Collection;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, UUID> {

    boolean existsByReporter_IdAndProduct_IdAndStatus(UUID reporterId, UUID productId, ReportStatus status);

    @Override
    @EntityGraph(attributePaths = {"reporter", "product", "product.seller", "reviewedBy"})
    Page<Report> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"reporter", "product", "product.seller", "reviewedBy"})
    Page<Report> findByStatus(ReportStatus status, Pageable pageable);

    @Query("""
            select r from Report r
              join fetch r.reporter
              join fetch r.product p
              join fetch p.seller
              left join fetch r.reviewedBy
            where r.id = :id
            """)
    Optional<Report> findWithDetailsById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Report r where r.id = :id")
    Optional<Report> findByIdForUpdate(@Param("id") UUID id);

    long countByStatus(ReportStatus status);

    List<Report> findTop5ByOrderByCreatedAtDesc();

    /** Rows are [productId, count]. Used to show pending reports next to each listing. */
    @Query("""
        select r.product.id, count(r) from Report r
        where r.product.id in :ids
          and r.status = com.revo.report.entity.ReportStatus.PENDING
        group by r.product.id
        """)
    List<Object[]> countPendingByProductIds(@Param("ids") Collection<UUID> ids);
}