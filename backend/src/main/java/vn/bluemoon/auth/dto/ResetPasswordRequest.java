package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Password reset confirmation request supplied to /api/v1/auth/reset")
public record ResetPasswordRequest(
    @Schema(description = "Single-use password reset token supplied via email (24-hour validity)", example = "reset-abc123", required = true)
    @NotBlank(message = "Reset token is required") String token,

    @Schema(description = "New password satisfying ADR-012 policy", example = "NewP@ssw0rd8", required = true)
    @NotBlank(message = "New password is required") @Size(min = 8, message = "Password must be at least 8 characters")
    String newPassword) {}
