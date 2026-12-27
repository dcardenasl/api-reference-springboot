package com.dcardenasl.apireference.product;

import java.time.Instant;
import java.util.UUID;

/** The {@code Product} response of Annex A.4. */
public record ProductView(
        UUID id,
        String sku,
        String name,
        String description,
        long priceCents,
        UUID categoryId,
        int stock,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static ProductView of(Product product) {
        return new ProductView(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getDescription(),
                product.getPriceCents(),
                product.getCategoryId(),
                product.getStock(),
                product.isActive(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
