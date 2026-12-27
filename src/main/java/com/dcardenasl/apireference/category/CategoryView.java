package com.dcardenasl.apireference.category;

import java.time.Instant;
import java.util.UUID;

/** The {@code Category} response of Annex A.4. */
public record CategoryView(UUID id, String name, String description, Instant createdAt, Instant updatedAt) {

    public static CategoryView of(Category category) {
        return new CategoryView(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt(),
                category.getUpdatedAt());
    }
}
