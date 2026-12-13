package vn.bluemoon.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.account.entity.Account;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AccountResponse(UUID id, String email, String fullName, String phone, String role, String status,
    Instant activatedAt, Instant createdAt, Instant updatedAt) {

  public static AccountResponse from(Account a) {
    return new AccountResponse(a.getId(), a.getEmail(), a.getFullName(), a.getPhone(), a.getRole(),
        a.getStatus(), a.getActivatedAt(), a.getCreatedAt(), a.getUpdatedAt());
  }
}
