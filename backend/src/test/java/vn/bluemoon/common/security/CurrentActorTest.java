package vn.bluemoon.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.config.JwtAuthenticationToken;

class CurrentActorTest {

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void returnsAuthenticatedAccountIdForAuditWrites() {
    UUID accountId = UUID.randomUUID();
    SecurityContextHolder.getContext().setAuthentication(
        new JwtAuthenticationToken(accountId, UUID.randomUUID(), "STAFF"));

    assertEquals(accountId, CurrentActor.accountIdOrNull());
  }

  @Test
  void returnsNullWithoutAuthenticatedPrincipal() {
    assertNull(CurrentActor.accountIdOrNull());
  }
}
