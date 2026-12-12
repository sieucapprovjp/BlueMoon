package vn.bluemoon.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = false)
public record ActivateAccountRequest(@NotBlank String token, @NotBlank String newPassword) {}
