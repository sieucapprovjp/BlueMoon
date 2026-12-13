package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Password reset response returned by /api/v1/auth/request-reset")
public record ResetResponse(
    @Schema(description = "Instruction message; never reveals whether the email belongs to an account", example = "If an ACTIVE account exists for this email, a reset link will be sent.", required = true)
    String message) {
  public ResetResponse {
  }
}
