package com.revo.review.repository;

import com.revo.review.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    boolean existsByProduct_IdAndReviewer_Id(UUID productId, UUID reviewerId);

    @EntityGraph(attributePaths = {"product", "reviewer", "reviewee"})
    Page<Review> findByReviewee_Id(UUID revieweeId, Pageable pageable);

    @EntityGraph(attributePaths = {"product", "reviewer", "reviewee"})
    Page<Review> findByReviewer_Id(UUID reviewerId, Pageable pageable);

    @EntityGraph(attributePaths = {"product", "reviewer", "reviewee"})
    Page<Review> findByProduct_Id(UUID productId, Pageable pageable);

    /** One row: [average rating (null if none), number of reviews]. */
    @Query("select avg(r.rating), count(r) from Review r where r.reviewee.id = :userId")
    List<Object[]> ratingSummary(@Param("userId") UUID userId);
}