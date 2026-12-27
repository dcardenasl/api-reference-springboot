package com.dcardenasl.apireference.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request bodies of the auth routes (names are snake_case on the wire). */
public final class AuthRequests {

    private AuthRequests() {}

    public record Login(
            @NotBlank @Email @Size(max = 254) String email,
            @NotNull @Size(max = 128) String password) {}

    public record Refresh(@NotBlank String refreshToken) {}

    public record Logout(@NotBlank String refreshToken) {}
}
