package vn.bluemoon.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.entity.AccountStatusEvent;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.account.repository.AccountStatusEventRepository;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.activation.service.PasswordResetEmailAdapter;
import vn.bluemoon.auth.entity.RefreshSession;
import vn.bluemoon.auth.exception.InvalidCredentialsException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
  @Mock AccountRepository accountRepository;
  @Mock AccountStatusEventRepository statusEventRepository;
  @Mock ActivationTokenRepository activationTokenRepository;
  @Mock ActivationTokenService activationTokenService;
  @Mock PasswordResetEmailAdapter resetEmailAdapter;
  @Mock PasswordEncoder passwordEncoder;
  @Mock JwtService jwtService;
  @Mock RefreshSessionService refreshSessionService;

  private AuthService service;

  @BeforeEach
  void setUp() {
    service = new AuthService(accountRepository, statusEventRepository, activationTokenRepository,
        activationTokenService, resetEmailAdapter, passwordEncoder, new PasswordPolicy(), jwtService,
        refreshSessionService, 5, Clock.fixed(Instant.parse("2026-12-13T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void loginIssuesAccessAndRefreshTokensForActiveAccount() {
    UUID accountId = UUID.randomUUID();
    UUID sessionId = UUID.randomUUID();
    Account account = account(accountId, Account.STATUS_ACTIVE);
    RefreshSession session = new RefreshSession();
    session.setId(sessionId);
    session.setAccountId(accountId);
    session.setExpiresAt(Instant.parse("2027-01-12T00:00:00Z"));
    when(accountRepository.findByEmailIgnoreCase("staff@example.com")).thenReturn(Optional.of(account));
    when(passwordEncoder.matches("Abcdefg1", "encoded")).thenReturn(true);
    when(refreshSessionService.createSession(accountId)).thenReturn(new RefreshSessionService.IssuedRefresh("refresh", session));
    when(jwtService.issueAccessToken(accountId, Account.ROLE_STAFF, sessionId))
        .thenReturn(new JwtService.IssuedToken("access", Instant.parse("2026-12-13T00:30:00Z")));

    AuthService.TokenPair result = service.login(" STAFF@example.com ", "Abcdefg1");

    assertThat(result.accessToken()).isEqualTo("access");
    assertThat(result.refreshToken()).isEqualTo("refresh");
    assertThat(result.refreshTokenExpiresAt()).isEqualTo(session.getExpiresAt());
  }

  @Test
  void pendingAccountCannotLogin() {
    Account account = account(UUID.randomUUID(), Account.STATUS_PENDING_ACTIVATION);
    when(accountRepository.findByEmailIgnoreCase("staff@example.com")).thenReturn(Optional.of(account));

    assertThatThrownBy(() -> service.login("staff@example.com", "Abcdefg1"))
        .isInstanceOf(InvalidCredentialsException.class);
    verify(refreshSessionService, never()).createSession(any());
  }

  @Test
  void activationConsumesValidTokenAndSetsPassword() {
    UUID accountId = UUID.randomUUID();
    String rawToken = "activation-secret";
    Account account = account(accountId, Account.STATUS_PENDING_ACTIVATION);
    ActivationToken token = token(accountId, rawToken);
    when(accountRepository.findLockedById(accountId)).thenReturn(Optional.of(account));
    when(activationTokenRepository.findByTokenHashAndAccountId(ActivationTokenService.hashToken(rawToken), accountId))
        .thenReturn(Optional.of(token));
    when(passwordEncoder.encode("Abcdefg1")).thenReturn("password-hash");
    when(accountRepository.save(account)).thenReturn(account);

    Account activated = service.activateAccount(accountId, rawToken, "Abcdefg1");

    assertThat(activated.getStatus()).isEqualTo(Account.STATUS_ACTIVE);
    assertThat(activated.getPasswordHash()).isEqualTo("password-hash");
    assertThat(token.getUsedAt()).isNotNull();
    verify(statusEventRepository).save(any(AccountStatusEvent.class));
  }

  @Test
  void passwordChangeKeepsCurrentSessionAndRevokesOthers() {
    UUID accountId = UUID.randomUUID();
    UUID currentSessionId = UUID.randomUUID();
    Account account = account(accountId, Account.STATUS_ACTIVE);
    when(accountRepository.findLockedById(accountId)).thenReturn(Optional.of(account));
    when(passwordEncoder.matches("Oldpass1", "encoded")).thenReturn(true);
    when(passwordEncoder.encode("Newpass2")).thenReturn("new-hash");
    when(accountRepository.save(account)).thenReturn(account);

    service.changeMyPassword(accountId, "Oldpass1", "Newpass2", currentSessionId);

    assertThat(account.getPasswordHash()).isEqualTo("new-hash");
    verify(refreshSessionService).revokeAllForAccountExcept(eq(accountId), eq(currentSessionId),
        eq(RefreshSessionService.REASON_PASSWORD_CHANGED));
  }

  @Test
  void passwordResetConsumesTokenAndRevokesEverySession() {
    UUID accountId = UUID.randomUUID();
    String rawToken = "reset-secret";
    Account account = account(accountId, Account.STATUS_ACTIVE);
    ActivationToken token = token(accountId, rawToken);
    when(activationTokenRepository.findByTokenHash(ActivationTokenService.hashToken(rawToken))).thenReturn(Optional.of(token));
    when(accountRepository.findLockedById(accountId)).thenReturn(Optional.of(account));
    when(activationTokenRepository.findLockedByTokenHash(ActivationTokenService.hashToken(rawToken))).thenReturn(Optional.of(token));
    when(passwordEncoder.encode("Newpass2")).thenReturn("new-hash");
    when(accountRepository.save(account)).thenReturn(account);

    Account reset = service.resetPassword(rawToken, "Newpass2");

    assertThat(reset.getPasswordHash()).isEqualTo("new-hash");
    assertThat(token.getUsedAt()).isNotNull();
    verify(refreshSessionService).revokeAllForAccount(accountId, RefreshSessionService.REASON_PASSWORD_RESET);
  }

  @Test
  void expiredPasswordResetTokenDoesNotChangePassword() {
    UUID accountId = UUID.randomUUID();
    String rawToken = "expired-reset";
    Account account = account(accountId, Account.STATUS_ACTIVE);
    ActivationToken token = token(accountId, rawToken);
    token.setExpiresAt(Instant.parse("2026-12-12T00:00:00Z"));
    when(activationTokenRepository.findByTokenHash(ActivationTokenService.hashToken(rawToken))).thenReturn(Optional.of(token));
    when(accountRepository.findLockedById(accountId)).thenReturn(Optional.of(account));
    when(activationTokenRepository.findLockedByTokenHash(ActivationTokenService.hashToken(rawToken))).thenReturn(Optional.of(token));

    assertThatThrownBy(() -> service.resetPassword(rawToken, "Newpass2"))
        .isInstanceOf(vn.bluemoon.auth.exception.InvalidTokenException.class);
    verify(passwordEncoder, never()).encode(any());
    verify(refreshSessionService, never()).revokeAllForAccount(any(), any());
  }

  @Test
  void resetRequestForUnknownEmailDoesNotCreateTokenOrSendEmail() {
    when(accountRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

    service.requestPasswordReset(" Missing@example.com ");

    verify(activationTokenService, never()).createPasswordResetToken(any());
    verify(resetEmailAdapter, never()).sendPasswordResetEmail(any(), any(), any());
  }

  private static Account account(UUID id, String status) {
    Account account = new Account();
    account.setId(id);
    account.setEmail("staff@example.com");
    account.setFullName("Staff User");
    account.setRole(Account.ROLE_STAFF);
    account.setStatus(status);
    account.setPasswordHash("encoded");
    account.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
    account.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
    return account;
  }

  private static ActivationToken token(UUID accountId, String rawToken) {
    ActivationToken token = new ActivationToken();
    token.setAccountId(accountId);
    token.setTokenHash(ActivationTokenService.hashToken(rawToken));
    token.setIssuedAt(Instant.parse("2026-12-12T00:00:00Z"));
    token.setExpiresAt(Instant.parse("2026-12-14T00:00:00Z"));
    return token;
  }
}
