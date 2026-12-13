package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Password reset request supplied to /api/v1/auth/request-reset")
public record ResetRequest(
    @Schema(description = "User's login email", example = "user@bluemoon.vn", required = true)
    @Email(message = "Email must be valid") @NotBlank(message = "Email is required") String email) {}
