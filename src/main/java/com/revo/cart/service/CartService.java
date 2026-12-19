package com.revo.cart.service;

import com.revo.cart.dto.CartResponse;
import com.revo.cart.dto.CartResponse.CartItemResponse;
import com.revo.cart.entity.CartItem;
import com.revo.cart.repository.CartItemRepository;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductImage;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductImageRepository;
import com.revo.product.repository.ProductRepository;
import com.revo.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CartService {

    private final CartItemRepository cartRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final UserRepository userRepository;

    public CartService(CartItemRepository cartRepository,
                       ProductRepository productRepository,
                       ProductImageRepository imageRepository,
                       UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CartResponse add(UUID userId, UUID productId) {
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        // Removed listings are hidden from the public, so they look like they don't exist
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ResourceNotFoundException("Product not found");
        }
        if (product.isOwnedBy(userId)) {
            throw new ConflictException("You cannot add your own listing to the cart");
        }
        if (product.getStatus() == ProductStatus.SOLD) {
            throw new ConflictException("This product has already been sold");
        }
        if (cartRepository.existsByUser_IdAndProduct_Id(userId, productId)) {
            throw new ConflictException("This product is already in your cart");
        }

        // getReferenceById makes a lightweight reference without another query
        cartRepository.save(new CartItem(userRepository.getReferenceById(userId), product));
        return buildCart(userId);
    }

    @Transactional(readOnly = true)
    public CartResponse get(UUID userId) {
        return buildCart(userId);
    }

    @Transactional
    public void removeItem(UUID userId, UUID productId) {
        CartItem item = cartRepository.findByUser_IdAndProduct_Id(userId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Item not found in your cart"));
        cartRepository.delete(item);
    }

    @Transactional
    public void clear(UUID userId) {
        cartRepository.clearByUserId(userId);
    }

    // ---------- Helpers ----------

    private CartResponse buildCart(UUID userId) {
        List<CartItem> rows = cartRepository.findAllWithProductByUserId(userId);

        // First image of every product in the cart, loaded in one query
        List<UUID> productIds = rows.stream().map(r -> r.getProduct().getId()).toList();
        Map<UUID, String> firstImage = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (ProductImage image : imageRepository.findByProduct_IdInOrderByDisplayOrderAsc(productIds)) {
                firstImage.putIfAbsent(image.getProduct().getId(), image.getImageUrl());
            }
        }

        List<CartItemResponse> items = rows.stream().map(r -> {
            Product p = r.getProduct();
            return new CartItemResponse(
                    r.getId(),
                    p.getId(),
                    p.getTitle(),
                    p.getPrice(),
                    firstImage.get(p.getId()),
                    p.getStatus(),
                    p.getSeller().getId(),
                    r.getCreatedAt());
        }).toList();

        return new CartResponse(items, items.size());
    }
}