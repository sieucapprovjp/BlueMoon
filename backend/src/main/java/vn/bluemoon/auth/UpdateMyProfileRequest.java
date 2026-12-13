package vn.bluemoon.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Only name and phone are editable; email, role and status are read-only (FR-AUTH-011). */
public class UpdateMyProfileRequest extends StrictAuthRequest {
  @NotBlank @Size(max = 255) public String fullName;
  @Size(max = 32) public String phone;
}
