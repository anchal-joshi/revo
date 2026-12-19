package com.revo.product.service;

import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.common.storage.ImageProperties;
import com.revo.common.storage.ImageStorageService;
import com.revo.common.storage.StoredImage;
import com.revo.common.util.TransactionCallbacks;
import com.revo.product.dto.ProductImageResponse;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductImage;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductImageRepository;
import com.revo.product.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ProductImageService {

    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final ImageStorageService imageStorageService;
    private final ImageProperties imageProperties;

    public ProductImageService(ProductRepository productRepository,
                               ProductImageRepository imageRepository,
                               ImageStorageService imageStorageService,
                               ImageProperties imageProperties) {
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.imageStorageService = imageStorageService;
        this.imageProperties = imageProperties;
    }

    @Transactional
    public List<ProductImageResponse> upload(UUID userId, UUID productId, List<MultipartFile> files) {
        Product product = loadOwnedForUpdate(userId, productId);
        requireAvailable(product);

        if (files == null || files.isEmpty()) {
            throw new BadRequestException("At least one image file is required");
        }

        List<ProductImage> existing = imageRepository.findByProduct_IdOrderByDisplayOrderAsc(productId);
        int max = imageProperties.maxImagesPerProduct();
        if (existing.size() + files.size() > max) {
            throw new BadRequestException("A listing can have at most " + max + " images. This listing has "
                    + existing.size() + " and you tried to add " + files.size());
        }
        int nextOrder = existing.isEmpty() ? 0 : existing.get(existing.size() - 1).getDisplayOrder() + 1;

        // If anything below fails and the transaction rolls back, remove what we already uploaded.
        List<StoredImage> uploaded = new ArrayList<>();
        TransactionCallbacks.afterRollback(
                () -> uploaded.forEach(s -> imageStorageService.delete(s.storageKey())));

        for (MultipartFile file : files) {
            uploaded.add(imageStorageService.uploadProductImage(file));
        }

        List<ProductImage> entities = new ArrayList<>();
        for (int i = 0; i < uploaded.size(); i++) {
            StoredImage stored = uploaded.get(i);
            entities.add(new ProductImage(product, stored.url(), stored.storageKey(), nextOrder + i));
        }

        return imageRepository.saveAll(entities).stream()
                .map(i -> new ProductImageResponse(i.getId(), i.getImageUrl(), i.getDisplayOrder()))
                .toList();
    }

    @Transactional
    public void delete(UUID userId, UUID productId, UUID imageId) {
        Product product = loadOwnedForUpdate(userId, productId);
        requireAvailable(product);

        ProductImage image = imageRepository.findByIdAndProduct_Id(imageId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found"));

        String storageKey = image.getStorageKey();
        imageRepository.delete(image);

        // Only touch Cloudinary once the database change is safely committed.
        TransactionCallbacks.afterCommit(() -> imageStorageService.delete(storageKey));
    }

    // ---------- Helpers ----------

    /** Locks the product row, then checks ownership. Hides removed listings from non-owners. */
    private Product loadOwnedForUpdate(UUID userId, UUID productId) {
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (!product.isOwnedBy(userId)) {
            if (product.getStatus() == ProductStatus.REMOVED) {
                throw new ResourceNotFoundException("Product not found");
            }
            throw new ForbiddenException("You do not have permission to modify this listing");
        }
        return product;
    }

    private void requireAvailable(Product product) {
        if (product.getStatus() == ProductStatus.SOLD) {
            throw new ConflictException("Images of a sold listing cannot be changed");
        }
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ConflictException("This listing has been removed");
        }
    }
}