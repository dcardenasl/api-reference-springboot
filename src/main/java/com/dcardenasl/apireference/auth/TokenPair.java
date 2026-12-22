package com.dcardenasl.apireference.auth;

/** Access and refresh tokens returned by sign in and renewal; {@code tokenType} is always {@code Bearer}. */
public record TokenPair(String accessToken, String refreshToken, String tokenType, long expiresIn) {

    public static final String BEARER = "Bearer";

    public static TokenPair of(String accessToken, String refreshToken, long expiresIn) {
        return new TokenPair(accessToken, refreshToken, BEARER, expiresIn);
    }
}
