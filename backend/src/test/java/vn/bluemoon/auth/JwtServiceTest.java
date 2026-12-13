package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
  private static final String SECRET = "0123456789abcdef0123456789abcdef";
  private final JwtService jwt = new JwtService(SECRET);

  @Test
  void roundTripsAccountRoleAndSession() {
    UUID account = UUID.randomUUID();
    UUID session = UUID.randomUUID();
    String token = jwt.issueAccessToken(account, "STAFF", session, Instant.now());
    var principal = jwt.verify(token).orElseThrow();
    assertThat(principal.accountId()).isEqualTo(account);
    assertThat(principal.role()).isEqualTo("STAFF");
    assertThat(principal.sessionId()).isEqualTo(session);
  }

  @Test
  void rejectsExpiredTamperedAndForeignTokens() {
    UUID id = UUID.randomUUID();
    String expired = jwt.issueAccessToken(id, "STAFF", id, Instant.now().minus(JwtService.ACCESS_TOKEN_TTL).minusSeconds(60));
    assertThat(jwt.verify(expired)).isEmpty();
    String valid = jwt.issueAccessToken(id, "STAFF", id, Instant.now());
    assertThat(jwt.verify(valid + "x")).isEmpty();
    assertThat(new JwtService("another-secret-another-secret-another").verify(valid)).isEmpty();
    assertThat(jwt.verify("not-a-jwt")).isEmpty();
  }

  @Test
  void accessTokensLastThirtyMinutes() {
    assertThat(JwtService.ACCESS_TOKEN_TTL.toMinutes()).isEqualTo(30);
  }
}
