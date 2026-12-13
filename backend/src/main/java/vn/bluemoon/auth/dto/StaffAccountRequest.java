package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to issue a new staff account via /api/v1/accounts (ADR-004/006)")
public record StaffAccountRequest(
    @Schema(description = "Staff member's login email", example = "staff@bluemoon.vn", required = true)
    @Email(message = "Email must be valid") @NotBlank(message = "Email is required") @Size(max = 320)
    String email,

    @Schema(description = "Staff member's full name", example = "Tran Van A", required = true)
    @NotBlank(message = "Full name is required") @Size(max = 255)
    String fullName,

    @Schema(description = "Optional staff phone", example = "0987654321", required = false)
    @Size(max = 32) String phone) {}
