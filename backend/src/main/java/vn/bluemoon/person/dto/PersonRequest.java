package vn.bluemoon.person.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PersonRequest(
    @NotBlank(message = "Full name is required")
    @Size(max = 255, message = "Full name must not exceed 255 characters")
    String fullName,

    @Pattern(regexp = "MALE|FEMALE|OTHER", message = "Gender must be MALE, FEMALE or OTHER")
    String gender,

    @Size(max = 32, message = "Phone must not exceed 32 characters")
    String phone,

    @Email(message = "Email should be valid")
    @Size(max = 320, message = "Email must not exceed 320 characters")
    String email,

    @Pattern(regexp = "^[0-9]{12}$", message = "National ID must be exactly 12 digits")
    String nationalId
) {
  // Normalize before bean validation so values like " a@x.com " pass @Email
  // and the entity-level normalization stays the single source of truth.
  public PersonRequest {
    if (fullName != null) {
      fullName = fullName.trim();
    }
    if (phone != null) {
      phone = phone.trim();
    }
    if (email != null) {
      email = email.trim();
    }
    if (nationalId != null) {
      nationalId = nationalId.trim();
    }
  }
}
