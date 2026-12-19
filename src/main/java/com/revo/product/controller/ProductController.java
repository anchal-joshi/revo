package com.revo.product.controller;

import com.revo.common.api.ApiResponse;
import com.revo.product.dto.ProductRequest;
import com.revo.product.dto.ProductResponse;
import com.revo.product.service.ProductService;
import com.revo.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.revo.product.entity.ProductStatus;

import com.revo.common.api.PageResponse;
import com.revo.product.dto.ProductSearchCriteria;
import com.revo.product.dto.ProductSortBy;
import com.revo.product.entity.DeliveryOption;
import com.revo.product.entity.ProductCondition;
import org.springframework.web.bind.annotation.RequestParam;
import java.math.BigDecimal;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Listing created", productService.create(principal.id(), request)));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<ProductResponse>> get(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.success("Product retrieved",
                productService.get(productId, principal)));
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ApiResponse<ProductResponse>> update(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId,
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Listing updated",
                productService.update(principal.id(), productId, request)));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<ApiResponse<Void>> deleteListing(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId) {
        productService.remove(principal.id(), productId);
        return ResponseEntity.ok(ApiResponse.success("Listing removed"));
    }

    @PatchMapping("/{productId}/remove")
    public ResponseEntity<ApiResponse<Void>> removeListing(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId) {
        productService.remove(principal.id(), productId);
        return ResponseEntity.ok(ApiResponse.success("Listing removed"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> browse(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String municipality,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) ProductCondition condition,
            @RequestParam(required = false) DeliveryOption deliveryOption,
            @RequestParam(required = false) ProductSortBy sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        ProductSearchCriteria criteria = new ProductSearchCriteria(
                keyword, categoryId, district, municipality, minPrice, maxPrice,
                condition, deliveryOption, sortBy);
        return ResponseEntity.ok(ApiResponse.success("Products retrieved",
                productService.search(criteria, page, size)));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> myListings(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Your listings retrieved",
                productService.myListings(principal.id(), status, page, size)));
    }

    @GetMapping("/recommended")
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> recommended(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Recommended products retrieved",
                productService.recommended(principal.id(), page, size)));
    }
}