package com.dcardenasl.apireference.user;

import java.time.Instant;
import java.util.UUID;

/** The {@code User} response of Annex A.4; the password hash is never part of it. */
public record UserView(
        UUID id, String email, String name, String role, boolean active, Instant createdAt, Instant updatedAt) {

    public static UserView of(User user) {
        return new UserView(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole().value(),
                user.isActive(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
