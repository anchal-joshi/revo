package com.revo.cart.repository;

import com.revo.cart.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CartItemRepository extends JpaRepository<CartItem, UUID> {

    @Query("""
            select c from CartItem c
              join fetch c.product p
              join fetch p.seller
            where c.user.id = :userId
            order by c.createdAt desc, c.id asc
            """)
    List<CartItem> findAllWithProductByUserId(@Param("userId") UUID userId);

    boolean existsByUser_IdAndProduct_Id(UUID userId, UUID productId);

    Optional<CartItem> findByUser_IdAndProduct_Id(UUID userId, UUID productId);

    @Modifying
    @Query("delete from CartItem c where c.user.id = :userId")
    int clearByUserId(@Param("userId") UUID userId);
}