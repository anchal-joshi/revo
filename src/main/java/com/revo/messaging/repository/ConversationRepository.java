package com.revo.messaging.repository;

import com.revo.messaging.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findByPurchaseRequest_Id(UUID purchaseRequestId);

    @Query("""
            select c from Conversation c
              join fetch c.purchaseRequest r
              join fetch r.product p
              join fetch p.seller
              join fetch r.buyer
            where c.id = :id
            """)
    Optional<Conversation> findWithDetailsById(@Param("id") UUID id);

    @Query(value = """
            select c from Conversation c
              join fetch c.purchaseRequest r
              join fetch r.product p
              join fetch p.seller
              join fetch r.buyer
            where p.seller.id = :userId or r.buyer.id = :userId
            order by coalesce((select max(m.createdAt) from Message m where m.conversation = c),
                              c.createdAt) desc,
                     c.id asc
            """,
            countQuery = """
            select count(c) from Conversation c
            where c.purchaseRequest.product.seller.id = :userId
               or c.purchaseRequest.buyer.id = :userId
            """)
    Page<Conversation> findAllForUser(@Param("userId") UUID userId, Pageable pageable);

    @Query("select c.purchaseRequest.product.id from Conversation c where c.id = :id")
    Optional<UUID> findProductIdById(@Param("id") UUID id);
}