package vn.bluemoon.testsupport;

import java.time.Instant;
import java.nio.ByteBuffer;
import java.util.UUID;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.client.RestTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.bluemoon.auth.JwtService;

/**
 * A6: feature routes require a bearer token. Adds a fresh STAFF access token (backed by a real, activated
 * account row so audit foreign keys hold) to every request made through {@code TestRestTemplate}.
 * Import it only in feature ITs; anonymous-behavior tests must not use it.
 */
@TestConfiguration
public class StaffBearerTestConfig {
  @Bean
  RestTemplateCustomizer staffBearerCustomizer(JwtService jwt, JdbcTemplate jdbc) {
    return restTemplate -> restTemplate.getInterceptors().add((request, body, execution) -> {
      UUID accountId = jdbc.queryForObject("""
          INSERT INTO account(email, full_name, role, status, password_hash, activated_at)
          VALUES ('it-staff@example.invalid', 'IT Staff', 'STAFF', 'ACTIVE', 'not-a-real-hash', CURRENT_TIMESTAMP)
          ON CONFLICT (email) DO UPDATE SET email = EXCLUDED.email RETURNING id
          """, UUID.class);
      UUID sessionId = UUID.randomUUID();
      UUID tokenHashPart = UUID.randomUUID();
      byte[] tokenHash = ByteBuffer.allocate(32)
          .putLong(sessionId.getMostSignificantBits()).putLong(sessionId.getLeastSignificantBits())
          .putLong(tokenHashPart.getMostSignificantBits()).putLong(tokenHashPart.getLeastSignificantBits()).array();
      jdbc.update("""
          INSERT INTO refresh_session (account_id, token_family_id, token_hash, issued_at, expires_at)
          VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '30 days')
          """, accountId, sessionId, tokenHash);
      request.getHeaders().setBearerAuth(jwt.issueAccessToken(accountId, "STAFF", sessionId, Instant.now()));
      return execution.execute(request, body);
    });
  }
}
