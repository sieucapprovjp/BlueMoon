package vn.bluemoon.auth.admin;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.account.entity.Account;

/** StaffAccountResponse: the account plus the post-commit activation-email outcome (ADR-012). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record IssuedAccountResponse(UUID id, String email, String fullName, String phone, String role,
    String status, Instant activatedAt, Instant createdAt, Instant updatedAt, boolean activationEmailSent) {

  public static IssuedAccountResponse of(Account a, boolean sent) {
    return new IssuedAccountResponse(a.getId(), a.getEmail(), a.getFullName(), a.getPhone(), a.getRole(),
        a.getStatus(), a.getActivatedAt(), a.getCreatedAt(), a.getUpdatedAt(), sent);
  }
}
