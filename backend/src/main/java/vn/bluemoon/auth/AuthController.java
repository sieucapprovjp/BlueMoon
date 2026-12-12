package vn.bluemoon.auth;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.common.security.AuthenticatedAccount;

/** A4 subset needed by A6: login, refresh, logout and the current account. */
@RestController
@RequestMapping("/api/v1")
public class AuthController {
  private final AuthService auth;
  private final AccountRepository accounts;

  public AuthController(AuthService auth, AccountRepository accounts) {
    this.auth = auth;
    this.accounts = accounts;
  }

  @PostMapping("/auth")
  public TokenPair login(@Valid @RequestBody LoginRequest request) {
    return auth.login(request.email(), request.password());
  }

  @PostMapping("/auth/refresh")
  public TokenPair refresh(@Valid @RequestBody RefreshRequest request) {
    return auth.refresh(request.refreshToken()).orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED,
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
}
