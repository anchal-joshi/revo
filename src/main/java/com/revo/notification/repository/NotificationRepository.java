package com.revo.notification.repository;

import com.revo.notification.entity.Notification;
import com.revo.notification.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    boolean existsByUser_IdAndTypeAndRelatedRequest_IdAndReadFalse(UUID userId, NotificationType type, UUID requestId);

    Page<Notification> findByUser_Id(UUID userId, Pageable pageable);

    Page<Notification> findByUser_IdAndReadFalse(UUID userId, Pageable pageable);

    long countByUser_IdAndReadFalse(UUID userId);

    Optional<Notification> findByIdAndUser_Id(UUID id, UUID userId);

    @Modifying
    @Query("""
            update Notification n set n.read = true, n.readAt = :now
            where n.user.id = :userId and n.read = false
            """)
    int markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying
    @Query("""
            update Notification n set n.read = true, n.readAt = :now
            where n.user.id = :userId
              and n.type = :type
              and n.relatedRequest.id = :requestId
              and n.read = false
            """)
    int markReadByRequest(@Param("userId") UUID userId,
                          @Param("type") NotificationType type,
                          @Param("requestId") UUID requestId,
                          @Param("now") Instant now);


    @Modifying
    @Query("delete from Notification n where n.user.id = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);
}