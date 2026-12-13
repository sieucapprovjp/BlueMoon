package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Login credentials supplied to /api/v1/auth/login")
public record LoginRequest(
    @Schema(description = "User login email", example = "user@bluemoon.vn", required = true)
    @Email(message = "Email must be valid") @NotBlank(message = "Email is required") @Size(max = 320)
    String email,

    @Schema(description = "User password satisfying ADR-012 policy", example = "Abc12345", required = true)
    @NotBlank(message = "Password is required")
    String password) {
}
