package vn.bluemoon.auth;

import jakarta.validation.constraints.NotBlank;

public class LoginRequest extends StrictAuthRequest {
  @NotBlank public String email;
  @NotBlank public String password;
}
