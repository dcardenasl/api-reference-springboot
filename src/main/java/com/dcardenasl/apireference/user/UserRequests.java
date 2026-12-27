package com.dcardenasl.apireference.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request bodies of the user routes (names are snake_case on the wire). In the update bodies an absent field is
 * kept as it is, and an explicit JSON null counts as absent because none of these fields can be cleared (a body
 * with nothing left is a 422 on {@code body}). Names are trimmed before they are validated (Annex A.4).
 */
public final class UserRequests {

    private UserRequests() {}

    private static String trim(String text) {
        return text == null ? null : text.strip();
    }

    public record Create(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 100) String name,
            @NotNull @Size(min = 12, max = 128) String password,
            Role role) {

        public Create {
            name = trim(name);
        }
    }

    public record Update(
            @Pattern(regexp = ".*\\S.*") @Email @Size(max = 254)
            String email,

            @Size(min = 1, max = 100) String name,
            Role role,
            Boolean active,
            @Size(min = 12, max = 128) String password) {

        public Update {
            name = trim(name);
        }

        public boolean isEmpty() {
            return email == null && name == null && role == null && active == null && password == null;
        }
    }

    public record SelfUpdate(
            @Size(min = 1, max = 100) String name,
            @Size(max = 128) String currentPassword,
            @Size(min = 12, max = 128) String newPassword) {

        public SelfUpdate {
            name = trim(name);
        }

        public boolean isEmpty() {
            return name == null && currentPassword == null && newPassword == null;
        }
    }
}
