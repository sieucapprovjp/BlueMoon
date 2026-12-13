package vn.bluemoon.auth.reset;

import jakarta.validation.constraints.NotBlank;
import vn.bluemoon.auth.StrictAuthRequest;

public class ResetPasswordRequest extends StrictAuthRequest {
  @NotBlank public String token;
  @NotBlank public String newPassword;
}
