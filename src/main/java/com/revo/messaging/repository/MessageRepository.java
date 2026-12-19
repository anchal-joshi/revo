package com.revo.messaging.repository;

import com.revo.messaging.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    @EntityGraph(attributePaths = {"sender"})
    Page<Message> findByConversation_Id(UUID conversationId, Pageable pageable);

    /** Newest first overall, so the first row seen for each conversation is its latest message. */
    @Query("""
            select m from Message m
              join fetch m.sender
            where m.conversation.id in :ids
              and m.createdAt = (select max(m2.createdAt) from Message m2
                                 where m2.conversation.id = m.conversation.id)
            order by m.createdAt desc, m.id desc
            """)
    List<Message> findLatestPerConversation(@Param("ids") Collection<UUID> ids);

    /** Rows are [conversationId, count]. */
    @Query("""
            select m.conversation.id, count(m) from Message m
            where m.conversation.id in :ids
              and m.sender.id <> :userId
              and m.readAt is null
            group by m.conversation.id
            """)
    List<Object[]> countUnread(@Param("ids") Collection<UUID> ids, @Param("userId") UUID userId);

    @Modifying
    @Query("""
            update Message m set m.readAt = :now
            where m.conversation.id = :conversationId
              and m.sender.id <> :userId
              and m.readAt is null
            """)
    int markRead(@Param("conversationId") UUID conversationId,
                 @Param("userId") UUID userId,
                 @Param("now") Instant now);
}