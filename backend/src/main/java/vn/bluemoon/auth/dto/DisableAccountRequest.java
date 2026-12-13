package vn.bluemoon.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record DisableAccountRequest(@NotBlank String reason) {}
