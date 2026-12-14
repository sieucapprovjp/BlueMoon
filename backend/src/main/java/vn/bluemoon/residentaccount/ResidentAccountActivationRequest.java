package vn.bluemoon.residentaccount;

import jakarta.validation.constraints.NotBlank;

public class ResidentAccountActivationRequest {
  @NotBlank public String token;
  @NotBlank public String newPassword;
}
