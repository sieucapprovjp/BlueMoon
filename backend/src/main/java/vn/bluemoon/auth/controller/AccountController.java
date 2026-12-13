package vn.bluemoon.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.service.AccountService;
import vn.bluemoon.auth.dto.*;
import vn.bluemoon.auth.service.AuthService;
import vn.bluemoon.config.JwtAuthenticationToken;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Accounts", description = "Staff account management (ADR-004/006)")
public class AccountController {

  private final AccountService accountService;
  private final AuthService authService;

  public AccountController(AccountService accountService, AuthService authService) {
    this.accountService = accountService;
    this.authService = authService;
  }

  @Operation(
    summary = "Issue a new staff account (PENDING_ACTIVATION)",
    description = "Creates an account with PENDING_ACTIVATION status. Staff receives activation link via email (24h validity, single-use)."
  )
  @ApiResponse(responseCode = "201", description = "Account created", content = @Content(schema = @Schema(implementation = StaffAccountResponse.class)))
  @ApiResponse(responseCode = "409", description = "Email already exists", content = @Content)
  @PostMapping("/accounts")
  public ResponseEntity<AccountResponse> issueStaffAccount(@Valid @RequestBody StaffAccountRequest request, Authentication authentication) {
    UUID actorId = ((JwtAuthenticationToken) authentication).accountId();
    AccountService.IssueResult result = accountService.issueStaffAccount(request.email(), request.fullName(), request.phone(), actorId);
    Account account = result.account();
    return ResponseEntity.status(201)
        .header("X-Activation-Email-Sent", Boolean.toString(result.activationEmailSent()))
        .body(toResponse(account));
  }

  @Operation(summary = "List accounts", description = "Returns accounts ordered by creation time descending, then id ascending.")
  @ApiResponse(responseCode = "200", description = "Paged account list", content = @Content(schema = @Schema(implementation = AccountListResponse.class)))
  @ApiResponse(responseCode = "401", description = "Unauthenticated", content = @Content)
  @GetMapping("/accounts")
  public ResponseEntity<AccountListResponse> listAccounts(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    if (page < 0 || size < 1 || size > 100) {
      throw new vn.bluemoon.auth.exception.InvalidAccountQueryException("Page must be nonnegative and size must be between 1 and 100.");
    }
    Page<Account> results = accountService.listAccounts(null, PageRequest.of(page, size,
        Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
    return ResponseEntity.ok(AccountListResponse.from(results.getContent().stream().map(AccountController::toResponse).toList(), PageMetadata.from(results)));
  }

  @Operation(
    summary = "Send replacement activation link to staff",
    description = "Re-issues a new 24h single-use activation link for a PENDING_ACTIVATION account. The previous link is invalidated."
  )
  @ApiResponse(responseCode = "200", description = "Replacement link processed", content = @Content)
  @ApiResponse(responseCode = "404", description = "Account not found or not PENDING_ACTIVATION", content = @Content)
  @Parameter(name = "accountId", description = "Account UUID", example = "11111111-1111-1111-1111-111111111111", required = true)
  @PostMapping("/accounts/{id}/send-replacement-activation-link")
  public ResponseEntity<AccountResponse> sendReplacementActivationLink(@PathVariable UUID id, Authentication authentication) {
    AccountService.IssueResult result = accountService.sendReplacementActivationLink(id, ((JwtAuthenticationToken) authentication).accountId());
    return ResponseEntity.ok().header("X-Activation-Email-Sent", Boolean.toString(result.activationEmailSent()))
        .body(toResponse(result.account()));
  }

  @Operation(
    summary = "Activate staff account with activation token",
    description = "Completes account activation. Changes status from PENDING_ACTIVATION to ACTIVE. Token is consumed single-use."
  )
  @ApiResponse(responseCode = "200", description = "Account activated successfully", content = @Content(schema = @Schema(implementation = AccountResponse.class)))
  @ApiResponse(responseCode = "401", description = "Invalid or expired token", content = @Content)
  @ApiResponse(responseCode = "404", description = "Account not found", content = @Content)
  @Parameter(name = "accountId", description = "Account UUID", example = "11111111-1111-1111-1111-111111111111", required = true)
  @PostMapping("/accounts/{id}/activate")
  public ResponseEntity<AccountResponse> activateAccount(@PathVariable UUID id, @Valid @RequestBody ActivateAccountRequest request) {
    return ResponseEntity.ok(toResponse(authService.activateAccount(id, request.token(), request.newPassword())));
  }

  @Operation(
    summary = "Disable staff account",
    description = "Changes account status to DISABLED. Revokes all refresh sessions for the account."
  )
  @ApiResponse(responseCode = "200", description = "Account disabled successfully", content = @Content(schema = @Schema(implementation = AccountResponse.class)))
  @ApiResponse(responseCode = "404", description = "Account not found", content = @Content)
  @Parameter(name = "accountId", description = "Account UUID", example = "11111111-1111-1111-1111-111111111111", required = true)
  @PostMapping("/accounts/{id}/disable")
  public ResponseEntity<AccountResponse> disableStaffAccount(@PathVariable UUID id, @Valid @RequestBody DisableAccountRequest request, Authentication authentication) {
    return ResponseEntity.ok(toResponse(accountService.disableStaffAccount(id, request.reason(), ((JwtAuthenticationToken) authentication).accountId())));
  }

  @Operation(
    summary = "Restore staff account from DISABLED to ACTIVE",
    description = "Changes status from DISABLED back to ACTIVE. Refresh sessions are not automatically restored."
  )
  @ApiResponse(responseCode = "200", description = "Account restored successfully", content = @Content(schema = @Schema(implementation = AccountResponse.class)))
  @ApiResponse(responseCode = "404", description = "Account not found or not DISABLED", content = @Content)
  @Parameter(name = "accountId", description = "Account UUID", example = "11111111-1111-1111-1111-111111111111", required = true)
  @PostMapping("/accounts/{id}/restore")
  public ResponseEntity<AccountResponse> restoreStaffAccount(@PathVariable UUID id, @Valid @RequestBody RestoreAccountRequest request, Authentication authentication) {
    return ResponseEntity.ok(toResponse(accountService.restoreStaffAccount(id, request.reason(), ((JwtAuthenticationToken) authentication).accountId())));
  }

  @Operation(
    summary = "Get current user profile (GET /me)",
    description = "Returns the authenticated user's profile. Email and role are read-only from this endpoint."
  )
  @ApiResponse(responseCode = "200", description = "User profile", content = @Content(schema = @Schema(implementation = AccountResponse.class)))
  @ApiResponse(responseCode = "401", description = "Unauthenticated", content = @Content)
  @GetMapping("/me")
  public ResponseEntity<AccountResponse> me(Authentication authentication) {
    return ResponseEntity.ok(toResponse(authService.getCurrentAccount(((JwtAuthenticationToken) authentication).accountId())));
  }

  @Operation(
    summary = "Update current user's display name and phone",
    description = "FR-AUTH-011: Email, role, and status cannot be changed here. Only fullName and phone are accepted."
  )
  @ApiResponse(responseCode = "200", description = "Profile updated", content = @Content(schema = @Schema(implementation = AccountResponse.class)))
  @ApiResponse(responseCode = "400", description = "Validation failed", content = @Content)
  @ApiResponse(responseCode = "401", description = "Unauthenticated", content = @Content)
  @PutMapping("/me")
  public ResponseEntity<AccountResponse> updateMyProfile(@Valid @RequestBody UpdateMyProfileRequest request, Authentication authentication) {
    return ResponseEntity.ok(toResponse(authService.updateMyProfile(((JwtAuthenticationToken) authentication).accountId(), request.fullName(), request.phone())));
  }

  @Operation(
    summary = "Change current user's password",
    description = "Validates current password, then replaces it with new password satisfying ADR-012 policy."
  )
  @ApiResponse(responseCode = "200", description = "Password changed successfully", content = @Content(schema = @Schema(implementation = AccountResponse.class)))
  @ApiResponse(responseCode = "400", description = "Current password incorrect or new password violates policy", content = @Content)
  @ApiResponse(responseCode = "401", description = "Unauthenticated", content = @Content)
  @PutMapping("/auth/change-password")
  public ResponseEntity<AccountResponse> changeMyPassword(@Valid @RequestBody ChangePasswordRequest request, Authentication authentication) {
    JwtAuthenticationToken principal = (JwtAuthenticationToken) authentication;
    Account account = authService.changeMyPassword(principal.accountId(), request.currentPassword(), request.newPassword(), principal.sessionId());
    return ResponseEntity.ok(toResponse(account));
  }

  private static AccountResponse toResponse(Account a) { return new AccountResponse(a.getId().toString(), a.getEmail(), a.getFullName(), a.getPhone(), a.getRole(), a.getStatus(), a.getActivatedAt(), a.getCreatedAt(), a.getUpdatedAt()); }
}
