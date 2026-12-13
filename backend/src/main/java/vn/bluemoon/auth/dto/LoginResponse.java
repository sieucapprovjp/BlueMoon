package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Login response returned by /api/v1/auth/login")
public record LoginResponse(
    @Schema(description = "JWT access token valid for 30 minutes", example = "eyJhbGciOiJIUzI1NiJ9...", required = true)
    String accessToken,

    @Schema(description = "Rotating refresh token valid for 30 days sliding window", example = "rhf...", required = true)
    String refreshToken,

    @Schema(description = "Access token expiration instant", example = "2026-12-13T13:03:00Z", required = true)
    Instant accessTokenExpiresAt,

    @Schema(description = "Refresh token expiration instant", example = "2026-01-13T13:03:00Z", required = true)
    Instant refreshTokenExpiresAt) {
  public LoginResponse {
    // Record components are implicitly final; no explicit constructor needed.
  }
}
