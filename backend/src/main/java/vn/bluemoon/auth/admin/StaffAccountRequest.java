package vn.bluemoon.auth.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import vn.bluemoon.auth.StrictAuthRequest;

public class StaffAccountRequest extends StrictAuthRequest {
  @NotBlank @Email @Size(max = 320) public String email;
  @NotBlank @Size(max = 255) public String fullName;
  @Size(max = 32) public String phone;
}
