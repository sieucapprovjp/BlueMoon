package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Password change request supplied to /api/v1/auth/change-password")
public record ChangePasswordRequest(
    @Schema(description = "User's current password", example = "OldP@ssw0rd", required = true)
    @NotBlank(message = "Current password is required") @Size(min = 8, message = "Password must be at least 8 characters")
    String currentPassword,

    @Schema(description = "New password satisfying ADR-012 policy", example = "NewP@ssw0rd8", required = true)
    @NotBlank(message = "New password is required") @Size(min = 8, message = "Password must be at least 8 characters")
    String newPassword) {}
