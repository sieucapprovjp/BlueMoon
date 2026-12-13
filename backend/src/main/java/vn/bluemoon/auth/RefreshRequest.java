package vn.bluemoon.auth;

import jakarta.validation.constraints.NotBlank;

public class RefreshRequest extends StrictAuthRequest {
  @NotBlank public String refreshToken;
}
