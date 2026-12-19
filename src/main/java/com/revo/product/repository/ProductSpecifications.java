package com.revo.product.repository;

import com.revo.product.dto.ProductSearchCriteria;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ProductSpecifications {

    private static final char ESCAPE = '\\';

    private ProductSpecifications() {
    }

    public static Specification<Product> matching(ProductSearchCriteria c) {
        return (root, query, cb) -> {
            // Fetch seller and category in the same query, but not for the count query
            if (query != null
                    && query.getResultType() != Long.class
                    && query.getResultType() != long.class) {
                root.fetch("seller", JoinType.INNER);
                root.fetch("category", JoinType.INNER);
            }

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ProductStatus.AVAILABLE));

            if (hasText(c.keyword())) {
                String pattern = likePattern(c.keyword());
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern, ESCAPE),
                        cb.like(cb.lower(root.get("description")), pattern, ESCAPE)));
            }
            if (c.categoryId() != null) {
                predicates.add(cb.equal(root.get("category").get("id"), c.categoryId()));
            }
            if (hasText(c.district())) {
                predicates.add(cb.equal(cb.lower(root.get("district")), lower(c.district())));
            }
            if (hasText(c.municipality())) {
                predicates.add(cb.equal(cb.lower(root.get("municipality")), lower(c.municipality())));
            }
            if (c.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), c.minPrice()));
            }
            if (c.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), c.maxPrice()));
            }
            if (c.condition() != null) {
                predicates.add(cb.equal(root.get("condition"), c.condition()));
            }
            if (c.deliveryOption() != null) {
                predicates.add(cb.equal(root.get("deliveryOption"), c.deliveryOption()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String lower(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    /** Lowercases and escapes LIKE wildcards so the user's text is matched literally. */
    private static String likePattern(String keyword) {
        String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}