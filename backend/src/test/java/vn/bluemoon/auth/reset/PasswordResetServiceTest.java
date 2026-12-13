package vn.bluemoon.auth.reset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.auth.AuthException;
import vn.bluemoon.auth.RefreshSessionRepository;

class PasswordResetServiceTest {
  private final AccountRepository accounts = mock(AccountRepository.class);
  private final PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
  private final RefreshSessionRepository sessions = mock(RefreshSessionRepository.class);
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
  private final PasswordResetService service = new PasswordResetService(accounts, tokens, sessions, encoder);
  private final UUID id = UUID.randomUUID();
  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account();
    account.setId(id);
    account.setEmail("staff@example.com");
    account.setStatus(Account.STATUS_ACTIVE);
    when(accounts.findByEmail("staff@example.com")).thenReturn(Optional.of(account));
    when(accounts.lockById(id)).thenReturn(Optional.of(account));
    when(tokens.saveAndFlush(any(PasswordResetToken.class))).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void issuesALinkOnlyForAnActiveAccountAndNormalizesTheEmail() {
    var link = service.request("  Staff@Example.COM ");

    assertThat(link).isPresent();
    assertThat(link.get().email()).isEqualTo("staff@example.com");
    verify(tokens).saveAndFlush(any(PasswordResetToken.class));
  }

  @Test
  void answersWithNothingForUnknownPendingOrDisabledAccounts() {
    assertThat(service.request("nobody@example.com")).isEmpty();
    for (String status : new String[] {Account.STATUS_PENDING_ACTIVATION, Account.STATUS_DISABLED}) {
      account.setStatus(status);
      assertThat(service.request("staff@example.com")).isEmpty();
    }
    verify(tokens, never()).saveAndFlush(any());
  }

  @Test
  void aNewRequestInvalidatesTheEarlierUnresolvedLink() {
    PasswordResetToken older = new PasswordResetToken();
    when(tokens.findUnresolvedByAccountId(id)).thenReturn(Optional.of(older));

    service.request("staff@example.com");

    assertThat(older.getInvalidatedAt()).isNotNull();
  }

  private PasswordResetToken usableToken(String raw) {
    PasswordResetToken token = new PasswordResetToken();
    token.setAccountId(id);
    token.setExpiresAt(Instant.now().plusSeconds(3600));
    when(tokens.lockByTokenHash(ActivationTokenService.hashToken(raw))).thenReturn(Optional.of(token));
    return token;
  }

  @Test
  void resetSetsTheHashedPasswordConsumesTheLinkAndRevokesEverySession() {
    PasswordResetToken token = usableToken("raw");

    Account result = service.reset("raw", "NewPassw0rd");

    assertThat(encoder.matches("NewPassw0rd", result.getPasswordHash())).isTrue();
    assertThat(token.getUsedAt()).isNotNull();
    verify(sessions).revokeAllForAccount(eq(id), any(Instant.class), eq("PASSWORD_RESET"));
  }

  @Test
  void anUnknownUsedOrExpiredLinkIs401() {
    assertThatThrownBy(() -> service.reset("missing", "NewPassw0rd"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));

    PasswordResetToken used = usableToken("used");
    used.setUsedAt(Instant.now());
    assertThatThrownBy(() -> service.reset("used", "NewPassw0rd"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));

    PasswordResetToken expired = usableToken("expired");
    expired.setExpiresAt(Instant.now().minusSeconds(1));
    assertThatThrownBy(() -> service.reset("expired", "NewPassw0rd"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
  }

  @Test
  void aLinkForAnAccountThatIsNoLongerActiveIs401() {
    usableToken("raw");
    account.setStatus(Account.STATUS_DISABLED);

    assertThatThrownBy(() -> service.reset("raw", "NewPassw0rd"))
        .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
  }

  @Test
  void aWeakPasswordIs422AndKeepsTheLinkUsable() {
    PasswordResetToken token = usableToken("raw");

    assertThatThrownBy(() -> service.reset("raw", "weak"))
        .isInstanceOfSatisfying(AuthException.class,
            e -> assertThat(e.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    assertThat(token.getUsedAt()).isNull();
    verify(sessions, never()).revokeAllForAccount(any(), any(), any());
  }
}
