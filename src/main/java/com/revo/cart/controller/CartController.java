package com.revo.cart.controller;

import com.revo.cart.dto.CartResponse;
import com.revo.cart.service.CartService;
import com.revo.common.api.ApiResponse;
import com.revo.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping("/items/{productId}")
    public ResponseEntity<ApiResponse<CartResponse>> add(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Added to cart", cartService.add(principal.id(), productId)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<CartResponse>> get(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return ResponseEntity.ok(ApiResponse.success("Cart retrieved", cartService.get(principal.id())));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<ApiResponse<Void>> removeItem(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId) {
        cartService.removeItem(principal.id(), productId);
        return ResponseEntity.ok(ApiResponse.success("Removed from cart"));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> clear(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        cartService.clear(principal.id());
        return ResponseEntity.ok(ApiResponse.success("Cart cleared"));
    }
}