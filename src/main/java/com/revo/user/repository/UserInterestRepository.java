package com.revo.user.repository;

import com.revo.user.entity.UserInterest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserInterestRepository extends JpaRepository<UserInterest, UUID> {

    @Query("select ui from UserInterest ui join fetch ui.category where ui.user.id = :userId")
    List<UserInterest> findAllWithCategoryByUserId(@Param("userId") UUID userId);

    @Query("select ui.category.id from UserInterest ui where ui.user.id = :userId")
    List<UUID> findCategoryIdsByUserId(@Param("userId") UUID userId);
}