package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Account resource representation returned by public endpoints")
public record AccountResponse(
    @Schema(description = "Account UUID", example = "11111111-1111-1111-1111-111111111111", required = true)
    String id,

    @Schema(description = "Trimmed/lowercase login email", example = "user@bluemoon.vn", required = true)
    String email,

    @Schema(description = "Staff display name", example = "Tran Van A", required = true)
    String fullName,

    @Schema(description = "Optional staff phone", example = "0987654321")
    String phone,

    @Schema(description = "Account role", example = "STAFF", required = true)
    String role,

    @Schema(description = "Account lifecycle status", example = "ACTIVE", required = true)
    String status,

    @Schema(description = "Account activation timestamp", example = "2026-12-13T10:00:00Z")
    Instant activatedAt,

    @Schema(description = "Account creation timestamp", example = "2026-12-13T09:30:00Z", required = true)
    Instant createdAt,

    @Schema(description = "Account last update timestamp", example = "2026-12-13T10:15:00Z")
    Instant updatedAt) {
  public AccountResponse {
  }
}
