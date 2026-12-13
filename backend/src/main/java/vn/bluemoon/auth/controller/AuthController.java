package vn.bluemoon.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.bluemoon.auth.dto.*;
import vn.bluemoon.auth.service.AuthService;
import vn.bluemoon.config.JwtAuthenticationToken;


@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Authentication and password management")
public class AuthController {

  private final AuthService authService;
  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @Operation(
    summary = "Login and issue JWT access + refresh tokens",
    description = "Authenticates an active account. Returns access token (30 min) and rotating refresh token (30 day sliding window)."
  )
  @ApiResponse(responseCode = "200", description = "Login successful", content = @Content(schema = @Schema(implementation = LoginResponse.class)))
  @ApiResponse(responseCode = "401", description = "Invalid credentials or disabled account", content = @Content)
  @PostMapping
  public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
    return ResponseEntity.ok(toLogin(authService.login(request.email(), request.password())));
  }

  @Operation(
    summary = "Refresh JWT tokens via refresh token rotation",
    description = "Rotates the current refresh token for a new pair. The supplied token is revoked and a new family entry created. Sliding 30-day expiry resets from last use."
  )
  @ApiResponse(responseCode = "200", description = "Tokens refreshed successfully", content = @Content(schema = @Schema(implementation = RefreshResponse.class)))
  @ApiResponse(responseCode = "401", description = "Invalid or revoked refresh token", content = @Content)
  @PostMapping("/refresh")
  public ResponseEntity<RefreshResponse> refresh(@Valid @RequestBody RefreshRequest request) {
    return ResponseEntity.ok(toRefresh(authService.refresh(request.refreshToken())));
  }

  @Operation(
    summary = "Logout and revoke current refresh token",
    description = "Marks the current refresh token as revoked. After logout, the token can no longer be used to refresh."
  )
  @ApiResponse(responseCode = "204", description = "Logged out successfully", content = @Content)
  @ApiResponse(responseCode = "401", description = "Already logged out or invalid token", content = @Content)
  @PostMapping("/logout")
  @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
  public void logout(Authentication authentication) {
    JwtAuthenticationToken principal = (JwtAuthenticationToken) authentication;
    authService.logout(principal.accountId(), principal.sessionId());
  }

  @Operation(
    summary = "Request password reset link",
    description = "Anti-enumeration: always returns 200. Only ACTIVE accounts receive a reset link. Per-email JVM throttling applies. Never reveals whether email exists in the system."
  )
  @ApiResponse(responseCode = "200", description = "Reset request processed", content = @Content(schema = @Schema(implementation = ResetResponse.class)))
  @PostMapping("/request-reset")
  public ResponseEntity<ResetResponse> requestPasswordReset(@Valid @RequestBody ResetRequest request) {
    authService.requestPasswordReset(request.email());
    return ResponseEntity.ok(new ResetResponse("If an ACTIVE account exists for this email, a reset link will be sent."));
  }

  @Operation(
    summary = "Reset password with single-use token",
    description = "Validates a 24-hour valid reset token issued via email. Replaces the user's password one-time."
  )
  @ApiResponse(responseCode = "200", description = "Password reset successfully", content = @Content(schema = @Schema(implementation = AccountResponse.class)))
  @ApiResponse(responseCode = "401", description = "Account not ACTIVE or token invalid/expired/consumed", content = @Content)
  @PostMapping("/reset")
  public ResponseEntity<AccountResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
    vn.bluemoon.account.entity.Account account = authService.resetPassword(request.token(), request.newPassword());
    return ResponseEntity.ok(new AccountResponse(account.getId().toString(), account.getEmail(), account.getFullName(),
        account.getPhone(), account.getRole(), account.getStatus(), account.getActivatedAt(), account.getCreatedAt(), account.getUpdatedAt()));
  }

  private static LoginResponse toLogin(AuthService.TokenPair tokens) {
    return new LoginResponse(tokens.accessToken(), tokens.refreshToken(), tokens.accessTokenExpiresAt(), tokens.refreshTokenExpiresAt());
  }

  private static RefreshResponse toRefresh(AuthService.TokenPair tokens) {
    return new RefreshResponse(tokens.accessToken(), tokens.refreshToken(), tokens.accessTokenExpiresAt(), tokens.refreshTokenExpiresAt());
  }
}
