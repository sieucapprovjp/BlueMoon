package vn.bluemoon.auth;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.common.security.AuthenticatedAccount;

/** Login, refresh, logout, the current account, profile update and password change (A4). */
@RestController
@RequestMapping("/api/v1")
public class AuthController {
  private final AuthService auth;
  private final AccountRepository accounts;
  private final AccountSelfService self;

  public AuthController(AuthService auth, AccountRepository accounts, AccountSelfService self) {
    this.auth = auth;
    this.accounts = accounts;
    this.self = self;
  }

  @PostMapping("/auth")
  public TokenPair login(@Valid @RequestBody LoginRequest request) {
    return auth.login(request.email, request.password);
  }

  @PostMapping("/auth/refresh")
  public TokenPair refresh(@Valid @RequestBody RefreshRequest request) {
    return auth.refresh(request.refreshToken).orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED,
        "UNAUTHENTICATED", "The refresh token is invalid or expired."));
  }

  @PostMapping("/auth/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(Authentication authentication) {
    AuthenticatedAccount principal = (AuthenticatedAccount) authentication.getPrincipal();
    auth.logout(principal.accountId(), principal.sessionId());
  }

  @GetMapping("/me")
  public AccountResponse me(Authentication authentication) {
    UUID id = ((AuthenticatedAccount) authentication.getPrincipal()).accountId();
    return accounts.findById(id).map(AccountResponse::from).orElseThrow(() -> new AuthException(
        HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required."));
  }

  @PutMapping("/me")
  public AccountResponse updateProfile(Authentication authentication,
      @Valid @RequestBody UpdateMyProfileRequest request) {
    UUID id = ((AuthenticatedAccount) authentication.getPrincipal()).accountId();
    return AccountResponse.from(self.updateProfile(id, request.fullName, request.phone));
  }

  @PutMapping("/auth/change-password")
  public AccountResponse changePassword(Authentication authentication,
      @Valid @RequestBody ChangePasswordRequest request) {
    AuthenticatedAccount principal = (AuthenticatedAccount) authentication.getPrincipal();
    return AccountResponse.from(self.changePassword(principal.accountId(), principal.sessionId(),
        request.currentPassword, request.newPassword));
  }
}
