package com.revo.user.repository;

import com.revo.user.entity.CustomInterest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CustomInterestRepository extends JpaRepository<CustomInterest, UUID> {

    List<CustomInterest> findByUser_IdOrderByCreatedAtAsc(UUID userId);
}