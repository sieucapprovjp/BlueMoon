package vn.bluemoon.auth;

import jakarta.validation.constraints.NotBlank;

public class ActivateAccountRequest extends StrictAuthRequest {
  @NotBlank public String token;
  @NotBlank public String newPassword;
}
