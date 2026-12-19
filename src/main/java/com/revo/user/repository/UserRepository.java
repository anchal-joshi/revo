package com.revo.user.repository;

import com.revo.user.entity.User;
import com.revo.user.entity.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByStatus(UserStatus status);

    List<User> findTop5ByOrderByCreatedAtDesc();

    boolean existsByDeletedEmailHash(String deletedEmailHash);
}