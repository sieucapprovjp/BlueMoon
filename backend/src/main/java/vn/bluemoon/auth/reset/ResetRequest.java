package vn.bluemoon.auth.reset;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import vn.bluemoon.auth.StrictAuthRequest;

public class ResetRequest extends StrictAuthRequest {
  @NotBlank @Email public String email;
}
