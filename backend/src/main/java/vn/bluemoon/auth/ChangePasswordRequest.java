package vn.bluemoon.auth;

import jakarta.validation.constraints.NotBlank;

public class ChangePasswordRequest extends StrictAuthRequest {
  @NotBlank public String currentPassword;
  @NotBlank public String newPassword;
}
