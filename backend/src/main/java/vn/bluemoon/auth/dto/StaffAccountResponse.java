package vn.bluemoon.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Staff account creation response returned by /api/v1/accounts")
public record StaffAccountResponse(
    @Schema(description = "Created account resource", required = true)
    AccountResponse account) {
  public StaffAccountResponse {
  }
}
