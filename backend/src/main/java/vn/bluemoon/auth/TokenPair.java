package vn.bluemoon.auth;

import java.time.Instant;

/** Shared shape of LoginResponse and RefreshResponse. */
public record TokenPair(String accessToken, String refreshToken, Instant accessTokenExpiresAt,
    Instant refreshTokenExpiresAt) {}
