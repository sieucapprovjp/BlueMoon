package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Refresh token rotation request supplied to /api/v1/auth/refresh")
public record RefreshRequest(
    @Schema(description = "Current refresh token", example = "rhf...", required = true)
    @NotBlank(message = "Refresh token is required") String refreshToken) {}
