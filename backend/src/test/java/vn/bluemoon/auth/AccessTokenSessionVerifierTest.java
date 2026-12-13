package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.common.security.AuthenticatedAccount;

@ExtendWith(MockitoExtension.class)
class AccessTokenSessionVerifierTest {
  @Mock RefreshSessionRepository sessions;
  @InjectMocks AccessTokenSessionVerifier verifier;

  @Test
  void acceptsOnlyAnActiveAccountWithAnUnrevokedUnexpiredSessionFamily() {
    UUID accountId = UUID.randomUUID();
    UUID familyId = UUID.randomUUID();
    AuthenticatedAccount principal = new AuthenticatedAccount(accountId, Account.ROLE_STAFF, familyId);
    when(sessions.existsActiveByAccountAndFamily(
        eq(accountId), eq(familyId), eq(Account.STATUS_ACTIVE), any(Instant.class))).thenReturn(true);

    assertThat(verifier.isActive(principal)).isTrue();
    verify(sessions).existsActiveByAccountAndFamily(
        eq(accountId), eq(familyId), eq(Account.STATUS_ACTIVE), any(Instant.class));
  }

  @Test
  void rejectsDisabledAccountsWithoutCheckingTheirSession() {
    UUID accountId = UUID.randomUUID();
    AuthenticatedAccount principal = new AuthenticatedAccount(accountId, Account.ROLE_STAFF, UUID.randomUUID());
    when(sessions.existsActiveByAccountAndFamily(
        eq(accountId), eq(principal.sessionId()), eq(Account.STATUS_ACTIVE), any(Instant.class))).thenReturn(false);

    assertThat(verifier.isActive(principal)).isFalse();
  }

  @Test
  void rejectsRevokedOrExpiredSessionFamilies() {
    UUID accountId = UUID.randomUUID();
    UUID familyId = UUID.randomUUID();
    AuthenticatedAccount principal = new AuthenticatedAccount(accountId, Account.ROLE_STAFF, familyId);
    when(sessions.existsActiveByAccountAndFamily(
        eq(accountId), eq(familyId), eq(Account.STATUS_ACTIVE), any(Instant.class))).thenReturn(false);

    assertThat(verifier.isActive(principal)).isFalse();
  }
}
