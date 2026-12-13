package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** An unexpired access token stops working the moment its account is no longer ACTIVE. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class DisabledAccountTokenIT {
  @Autowired TestRestTemplate rest;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  private UUID accountId;

  @AfterEach
  void cleanUp() {
    if (accountId != null) {
      jdbc.update("DELETE FROM account WHERE id = ?", accountId);
    }
  }

  @Test
  void rejectsAnUnexpiredTokenAfterTheAccountIsDisabledAndAcceptsItAgainWhenRestored() {
    accountId = jdbc.queryForObject("""
        INSERT INTO account(email, full_name, role, status, password_hash, activated_at)
        VALUES ('it-disabled-token@example.invalid', 'IT Disabled', 'STAFF', 'ACTIVE', 'not-a-real-hash',
                CURRENT_TIMESTAMP)
        RETURNING id
        """, UUID.class);
    String token = jwt.issueAccessToken(accountId, "STAFF", UUID.randomUUID(), Instant.now());

    assertThat(me(token)).isEqualTo(HttpStatus.OK);

    jdbc.update("UPDATE account SET status = 'DISABLED' WHERE id = ?", accountId);
    assertThat(me(token)).isEqualTo(HttpStatus.UNAUTHORIZED);

    jdbc.update("UPDATE account SET status = 'ACTIVE' WHERE id = ?", accountId);
    assertThat(me(token)).isEqualTo(HttpStatus.OK);
  }

  @Test
  void rejectsATokenForAnAccountThatNoLongerExists() {
    String token = jwt.issueAccessToken(UUID.randomUUID(), "STAFF", UUID.randomUUID(), Instant.now());
    assertThat(me(token)).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  private HttpStatus me(String token) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(token);
    return HttpStatus.valueOf(rest.exchange("/api/v1/me", HttpMethod.GET, new HttpEntity<>(headers), String.class)
        .getStatusCode().value());
  }
}
