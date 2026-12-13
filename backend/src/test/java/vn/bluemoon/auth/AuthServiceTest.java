package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.activation.service.ActivationTokenService;

class AuthServiceTest {
  private final AccountRepository accounts = mock(AccountRepository.class);
  private final RefreshSessionRepository sessions = mock(RefreshSessionRepository.class);
  private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
  private final JwtService jwt = new JwtService("0123456789abcdef0123456789abcdef");
  private AuthService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new AuthService(accounts, sessions, encoder, jwt);
    account = new Account();
    account.setId(UUID.randomUUID());
    account.setEmail("staff@example.com");
    account.setRole(Account.ROLE_STAFF);
    account.setStatus(Account.STATUS_ACTIVE);
    account.setPasswordHash(encoder.encode("Passw0rdOK"));
    when(accounts.findByEmail("staff@example.com")).thenReturn(Optional.of(account));
    when(accounts.findById(account.getId())).thenReturn(Optional.of(account));
    when(sessions.saveAndFlush(any(RefreshSession.class))).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void loginNormalizesEmailAndIssuesBothTokens() {
    TokenPair pair = service.login("  Staff@Example.com ", "Passw0rdOK");
    assertThat(jwt.verify(pair.accessToken()).orElseThrow().accountId()).isEqualTo(account.getId());
    assertThat(pair.refreshToken()).isNotBlank();
    assertThat(pair.refreshTokenExpiresAt()).isAfter(Instant.now().plusSeconds(29L * 24 * 3600));
  }

  @Test
  void loginFailuresShareOneIndistinguishableError() {
    assertThatThrownBy(() -> service.login("staff@example.com", "wrong")).isInstanceOf(AuthException.class)
        .hasMessage("Invalid email or password.");
    assertThatThrownBy(() -> service.login("nobody@example.com", "Passw0rdOK")).isInstanceOf(AuthException.class)
        .hasMessage("Invalid email or password.");
    account.setStatus(Account.STATUS_DISABLED);
    assertThatThrownBy(() -> service.login("staff@example.com", "Passw0rdOK")).isInstanceOf(AuthException.class);
  }

  @Test
  void refreshRotatesTheSessionInTheSameFamily() {
    RefreshSession current = session(false);
    when(sessions.findByTokenHash(ActivationTokenService.hashToken("raw"))).thenReturn(Optional.of(current));
    TokenPair pair = service.refresh("raw").orElseThrow();
    assertThat(current.getRevocationReason()).isEqualTo("ROTATED");
    assertThat(pair.refreshToken()).isNotEqualTo("raw");
  }

  @Test
  void reusedRefreshTokenRevokesTheWholeFamily() {
    RefreshSession reused = session(true);
    when(sessions.findByTokenHash(ActivationTokenService.hashToken("raw"))).thenReturn(Optional.of(reused));
    assertThat(service.refresh("raw")).isEmpty();
    verify(sessions).revokeFamily(eq(reused.getTokenFamilyId()), any(Instant.class), eq("REUSE_DETECTED"));
  }

  @Test
  void unknownOrExpiredRefreshTokensAreRejected() {
    assertThat(service.refresh("unknown")).isEmpty();
    RefreshSession expired = session(false);
    expired.setExpiresAt(Instant.now().minusSeconds(1));
    when(sessions.findByTokenHash(ActivationTokenService.hashToken("old"))).thenReturn(Optional.of(expired));
    assertThat(service.refresh("old")).isEmpty();
  }

  @Test
  void logoutRequiresAnActiveSessionOwnedByTheCaller() {
    UUID family = UUID.randomUUID();
    when(sessions.findActiveByFamily(family)).thenReturn(List.of());
    assertThatThrownBy(() -> service.logout(account.getId(), family)).isInstanceOf(AuthException.class);
    RefreshSession active = session(false);
    active.setTokenFamilyId(family);
    when(sessions.findActiveByFamily(family)).thenReturn(List.of(active));
    service.logout(account.getId(), family);
    verify(sessions).revokeFamily(eq(family), any(Instant.class), eq("LOGOUT"));
  }

  private RefreshSession session(boolean revoked) {
    RefreshSession s = new RefreshSession();
    s.setAccountId(account.getId());
    s.setTokenFamilyId(UUID.randomUUID());
    s.setExpiresAt(Instant.now().plusSeconds(3600));
    if (revoked) s.revoke(Instant.now(), "ROTATED");
    return s;
  }
}
