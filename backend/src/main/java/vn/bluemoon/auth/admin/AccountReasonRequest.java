package vn.bluemoon.auth.admin;

import jakarta.validation.constraints.NotBlank;
import vn.bluemoon.auth.StrictAuthRequest;

/** Body of disableStaffAccount and restoreStaffAccount: a required, audited reason (FR-AUTH-012). */
public class AccountReasonRequest extends StrictAuthRequest {
  @NotBlank public String reason;
}
