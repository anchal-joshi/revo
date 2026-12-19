package com.revo.common.storage;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.StorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
public class ImageStorageService {

    private static final Logger log = LoggerFactory.getLogger(ImageStorageService.class);

    private final Cloudinary cloudinary;
    private final CloudinaryProperties cloudinaryProperties;
    private final ImageProperties imageProperties;

    public ImageStorageService(Cloudinary cloudinary,
                               CloudinaryProperties cloudinaryProperties,
                               ImageProperties imageProperties) {
        this.cloudinary = cloudinary;
        this.cloudinaryProperties = cloudinaryProperties;
        this.imageProperties = imageProperties;
    }

    public StoredImage uploadProductImage(MultipartFile file) {
        return upload(file, cloudinaryProperties.folder());
    }

    public StoredImage uploadProfileImage(MultipartFile file) {
        return upload(file, cloudinaryProperties.profileFolder());
    }

    /** Best effort. A failure is logged, not thrown, so it never blocks a database change. */
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            cloudinary.uploader().destroy(storageKey, ObjectUtils.asMap(
                    "resource_type", "image",
                    "invalidate", true));
        } catch (IOException | RuntimeException ex) {
            log.warn("Could not delete image {} from Cloudinary", storageKey, ex);
        }
    }

    // ---------- Internals ----------

    private StoredImage upload(MultipartFile file, String folder) {
        byte[] bytes = validateAndRead(file);
        try {
            Map<?, ?> result = cloudinary.uploader().upload(bytes, ObjectUtils.asMap(
                    "folder", folder,
                    "resource_type", "image"));
            return new StoredImage((String) result.get("secure_url"), (String) result.get("public_id"));
        } catch (IOException | RuntimeException ex) {
            log.error("Image upload to Cloudinary failed", ex);
            throw new StorageException("Image upload failed. Please try again later.");
        }
    }

    private byte[] validateAndRead(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("An image file is required");
        }
        if (file.getSize() > imageProperties.maxFileSizeBytes()) {
            throw new BadRequestException("Image is too large. Maximum size is "
                    + (imageProperties.maxFileSizeBytes() / (1024 * 1024)) + " MB");
        }
        if (file.getContentType() == null
                || !imageProperties.allowedContentTypes().contains(file.getContentType().toLowerCase())) {
            throw new BadRequestException("Unsupported image type. Allowed: JPEG, PNG, WebP");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Could not read the uploaded file");
        }

        String detected = detectContentType(bytes);
        if (detected == null || !imageProperties.allowedContentTypes().contains(detected)) {
            throw new BadRequestException("The file is not a valid JPEG, PNG or WebP image");
        }
        return bytes;
    }

    /** Identifies the format from the file's first bytes, ignoring whatever the client claimed. */
    private static String detectContentType(byte[] b) {
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "image/png";
        }
        if (b.length >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}