package vn.bluemoon.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RestoreAccountRequest(@NotBlank String reason) {}
