package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Self profile update request supplied to /api/v1/me (PUT)")
public record UpdateMyProfileRequest(
    @Schema(description = "User's own display name. Email, role, and status cannot be changed here (FR-AUTH-011)", example = "Tran Van A", required = true)
    @NotBlank(message = "Full name must not be blank") @Size(max = 255)
    String fullName,

    @Schema(description = "Optional phone number", example = "0987654321", required = false)
    @Size(max = 32) String phone) {}
