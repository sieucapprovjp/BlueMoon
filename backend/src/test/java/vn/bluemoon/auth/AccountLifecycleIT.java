package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.bluemoon.mail.EmailDelivery;

/** Lane A end to end against PostgreSQL: issue, activate, sign in, profile, password, reset, disable, restore. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class AccountLifecycleIT {
  private static final String STAFF_EMAIL = "it-lifecycle-staff@example.invalid";
  private static final Pattern TOKEN = Pattern.compile("token=([^\\s&]+)");

  @Autowired TestRestTemplate rest;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @MockitoBean EmailDelivery delivery;

  private String adminBearer;
  private UUID createdAdminId;
  private UUID adminSessionId;

  @BeforeEach
  void signInAsTheAdministrator() {
    // At most one ACCOUNT_ADMIN may ever exist, so reuse it when another test already created it.
    UUID adminId = jdbc.query("SELECT id FROM account WHERE role = 'ACCOUNT_ADMIN'", (rs, n) -> (UUID) rs.getObject(1))
        .stream().findFirst().orElse(null);
    if (adminId == null) {
      adminId = jdbc.queryForObject("""
          INSERT INTO account(email, full_name, role, status, password_hash, activated_at)
          VALUES ('it-admin@example.invalid', 'IT Admin', 'ACCOUNT_ADMIN', 'ACTIVE', 'not-a-real-hash',
                  CURRENT_TIMESTAMP) RETURNING id
          """, UUID.class);
      createdAdminId = adminId; // removed afterwards so BootstrapIT still sees the store it expects
    }
    adminSessionId = UUID.randomUUID();
    UUID tokenHashPart = UUID.randomUUID();
    byte[] tokenHash = ByteBuffer.allocate(32)
        .putLong(adminSessionId.getMostSignificantBits()).putLong(adminSessionId.getLeastSignificantBits())
        .putLong(tokenHashPart.getMostSignificantBits()).putLong(tokenHashPart.getLeastSignificantBits()).array();
    jdbc.update("""
        INSERT INTO refresh_session (account_id, token_family_id, token_hash, issued_at, expires_at)
        VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '30 days')
        """, adminId, adminSessionId, tokenHash);
    adminBearer = "Bearer " + jwt.issueAccessToken(adminId, "ACCOUNT_ADMIN", adminSessionId, Instant.now());
    when(delivery.send(anyString(), anyString(), anyString())).thenReturn(true);
  }

  @AfterEach
  void cleanUp() {
    if (adminSessionId != null) {
      jdbc.update("DELETE FROM refresh_session WHERE token_family_id = ?", adminSessionId);
      adminSessionId = null;
    }
    List<UUID> ids = jdbc.query("SELECT id FROM account WHERE email = ?", (rs, n) -> (UUID) rs.getObject(1), STAFF_EMAIL);
    for (UUID id : ids) {
      jdbc.update("DELETE FROM refresh_session WHERE account_id = ?", id);
      jdbc.update("DELETE FROM account_password_reset_token WHERE account_id = ?", id);
      jdbc.update("UPDATE account_activation_token SET replacement_of_id = NULL WHERE account_id = ?", id);
      jdbc.update("DELETE FROM account_activation_token WHERE account_id = ?", id);
      jdbc.update("DELETE FROM account_status_event WHERE account_id = ?", id);
      jdbc.update("DELETE FROM account WHERE id = ?", id);
    }
    if (createdAdminId != null) {
      jdbc.update("DELETE FROM account WHERE id = ?", createdAdminId);
      createdAdminId = null;
    }
  }

  private HttpEntity<Object> as(String bearer, Object body) {
    HttpHeaders headers = new HttpHeaders();
    if (bearer != null) headers.set("Authorization", bearer);
    return new HttpEntity<>(body, headers);
  }

  @SuppressWarnings("unchecked")
  private ResponseEntity<Map<String, Object>> call(HttpMethod method, String path, String bearer, Object body) {
    return (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>) rest.exchange(path, method, as(bearer, body), Map.class);
  }

  private String lastEmailToken() {
    ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
    verify(delivery, timeout(5000).atLeastOnce()).send(eq(STAFF_EMAIL), anyString(), body.capture());
    Matcher m = TOKEN.matcher(body.getAllValues().get(body.getAllValues().size() - 1));
    assertThat(m.find()).isTrue();
    return m.group(1);
  }

  private Map<String, Object> login(String password) {
    ResponseEntity<Map<String, Object>> r =
        call(HttpMethod.POST, "/api/v1/auth", null, Map.of("email", STAFF_EMAIL, "password", password));
    assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
    return r.getBody();
  }

  private String issueAndActivate(String password) {
    ResponseEntity<Map<String, Object>> issued = call(HttpMethod.POST, "/api/v1/accounts", adminBearer,
        Map.of("email", STAFF_EMAIL, "fullName", "IT Staff", "phone", "0900000000"));
    assertThat(issued.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(issued.getBody()).containsEntry("status", "PENDING_ACTIVATION").containsEntry("activationEmailSent", true);
    String id = (String) issued.getBody().get("id");
    ResponseEntity<Map<String, Object>> activated = call(HttpMethod.POST, "/api/v1/accounts/" + id + "/activate", null,
        Map.of("token", lastEmailToken(), "newPassword", password));
    assertThat(activated.getStatusCode()).isEqualTo(HttpStatus.OK);
    return id;
  }

  @Test
  void issueActivateProfileAndPasswordChange() {
    String id = issueAndActivate("FirstPassw0rd");

    assertThat(call(HttpMethod.POST, "/api/v1/accounts", adminBearer,
        Map.of("email", STAFF_EMAIL.toUpperCase(), "fullName", "Dup")).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(call(HttpMethod.POST, "/api/v1/accounts/" + id + "/send-replacement-activation-link", adminBearer, null)
        .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    Map<String, Object> first = login("FirstPassw0rd");
    Map<String, Object> second = login("FirstPassw0rd");
    String staffBearer = "Bearer " + first.get("accessToken");
    String otherDeviceBearer = "Bearer " + second.get("accessToken");

    // Staff cannot use administrator operations.
    assertThat(call(HttpMethod.GET, "/api/v1/accounts", staffBearer, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

    ResponseEntity<Map<String, Object>> profile =
        call(HttpMethod.PUT, "/api/v1/me", staffBearer, Map.of("fullName", "Renamed Staff"));
    assertThat(profile.getBody()).containsEntry("fullName", "Renamed Staff").containsEntry("email", STAFF_EMAIL);

    assertThat(call(HttpMethod.PUT, "/api/v1/auth/change-password", staffBearer,
        Map.of("currentPassword", "wrong", "newPassword", "SecondPassw0rd")).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(call(HttpMethod.PUT, "/api/v1/auth/change-password", staffBearer,
        Map.of("currentPassword", "FirstPassw0rd", "newPassword", "SecondPassw0rd")).getStatusCode())
        .isEqualTo(HttpStatus.OK);

    // The other session is revoked, the current one keeps working, and only the new password signs in.
    assertThat(call(HttpMethod.POST, "/api/v1/auth/refresh", null, Map.of("refreshToken", second.get("refreshToken")))
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(call(HttpMethod.GET, "/api/v1/me", otherDeviceBearer, null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(call(HttpMethod.GET, "/api/v1/me", staffBearer, null).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(call(HttpMethod.POST, "/api/v1/auth/refresh", null, Map.of("refreshToken", first.get("refreshToken")))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(call(HttpMethod.POST, "/api/v1/auth", null, Map.of("email", STAFF_EMAIL, "password", "FirstPassw0rd"))
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    login("SecondPassw0rd");
  }

  @Test
  void disableBlocksSignInAndRestoreReopensIt() {
    String id = issueAndActivate("FirstPassw0rd");
    Map<String, Object> session = login("FirstPassw0rd");

    assertThat(call(HttpMethod.POST, "/api/v1/accounts/" + id + "/disable", adminBearer, Map.of("reason", " ")).getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    ResponseEntity<Map<String, Object>> disabled =
        call(HttpMethod.POST, "/api/v1/accounts/" + id + "/disable", adminBearer, Map.of("reason", "Left the board"));
    assertThat(disabled.getBody()).containsEntry("status", "DISABLED");
    assertThat(call(HttpMethod.POST, "/api/v1/accounts/" + id + "/disable", adminBearer, Map.of("reason", "again"))
        .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    assertThat(call(HttpMethod.POST, "/api/v1/auth", null, Map.of("email", STAFF_EMAIL, "password", "FirstPassw0rd"))
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(call(HttpMethod.POST, "/api/v1/auth/refresh", null, Map.of("refreshToken", session.get("refreshToken")))
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(call(HttpMethod.GET, "/api/v1/me", "Bearer " + session.get("accessToken"), null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM account_status_event WHERE account_id = ?::uuid AND reason = ?",
        Integer.class, id, "Left the board")).isEqualTo(1);

    assertThat(call(HttpMethod.POST, "/api/v1/accounts/" + id + "/restore", adminBearer, Map.of("reason", "Returned"))
        .getBody()).containsEntry("status", "ACTIVE");
    login("FirstPassw0rd");
  }

  @Test
  void aReplacementLinkInvalidatesTheOldOneAndFailureIsReported() {
    when(delivery.send(anyString(), anyString(), anyString())).thenReturn(false);
    ResponseEntity<Map<String, Object>> issued = call(HttpMethod.POST, "/api/v1/accounts", adminBearer,
        Map.of("email", STAFF_EMAIL, "fullName", "IT Staff"));
    assertThat(issued.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(issued.getBody()).containsEntry("activationEmailSent", false).containsEntry("status", "PENDING_ACTIVATION");
    String id = (String) issued.getBody().get("id");
    String oldToken = lastEmailToken();

    when(delivery.send(anyString(), anyString(), anyString())).thenReturn(true);
    ResponseEntity<Map<String, Object>> replaced =
        call(HttpMethod.POST, "/api/v1/accounts/" + id + "/send-replacement-activation-link", adminBearer, null);
    assertThat(replaced.getBody()).containsEntry("activationEmailSent", true);
    String newToken = lastEmailToken();
    assertThat(newToken).isNotEqualTo(oldToken);

    assertThat(call(HttpMethod.POST, "/api/v1/accounts/" + id + "/activate", null,
        Map.of("token", oldToken, "newPassword", "FirstPassw0rd")).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(call(HttpMethod.POST, "/api/v1/accounts/" + id + "/activate", null,
        Map.of("token", newToken, "newPassword", "FirstPassw0rd")).getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  void passwordResetEndToEnd() {
    issueAndActivate("FirstPassw0rd");
    Map<String, Object> session = login("FirstPassw0rd");

    ResponseEntity<Map<String, Object>> unknown =
        call(HttpMethod.POST, "/api/v1/auth/request-reset", null, Map.of("email", "nobody@example.invalid"));
    ResponseEntity<Map<String, Object>> known =
        call(HttpMethod.POST, "/api/v1/auth/request-reset", null, Map.of("email", STAFF_EMAIL));
    assertThat(unknown.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(known.getBody()).isEqualTo(unknown.getBody());

    ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
    verify(delivery, timeout(5000).atLeastOnce()).send(eq(STAFF_EMAIL), eq("Đặt lại mật khẩu BlueMoon"), body.capture());
    Matcher m = TOKEN.matcher(body.getValue());
    assertThat(m.find()).isTrue();
    String token = m.group(1);

    assertThat(call(HttpMethod.POST, "/api/v1/auth/reset", null, Map.of("token", token, "newPassword", "weak"))
        .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(call(HttpMethod.POST, "/api/v1/auth/reset", null, Map.of("token", token, "newPassword", "ResetPassw0rd"))
        .getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(call(HttpMethod.POST, "/api/v1/auth/reset", null, Map.of("token", token, "newPassword", "ResetPassw0rd2"))
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

    assertThat(call(HttpMethod.POST, "/api/v1/auth/refresh", null, Map.of("refreshToken", session.get("refreshToken")))
        .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    login("ResetPassw0rd");
  }

  @Test
  void aPendingAccountGetsNoResetLink() {
    call(HttpMethod.POST, "/api/v1/accounts", adminBearer, Map.of("email", STAFF_EMAIL, "fullName", "IT Staff"));

    assertThat(call(HttpMethod.POST, "/api/v1/auth/request-reset", null, Map.of("email", STAFF_EMAIL)).getStatusCode())
        .isEqualTo(HttpStatus.OK);
    assertThat(jdbc.queryForObject("""
        SELECT count(*) FROM account_password_reset_token t JOIN account a ON a.id = t.account_id WHERE a.email = ?
        """, Integer.class, STAFF_EMAIL)).isZero();
  }
}
