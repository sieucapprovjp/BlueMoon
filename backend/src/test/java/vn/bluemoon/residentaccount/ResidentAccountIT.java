package vn.bluemoon.residentaccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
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
import vn.bluemoon.activation.service.ActivationEmailAdapter;
import vn.bluemoon.auth.JwtService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class ResidentAccountIT {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  @Autowired TestRestTemplate rest;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @MockitoBean ActivationEmailAdapter activationEmail;

  private final LocalDate today = LocalDate.now(BUILDING_ZONE);
  private UUID householdId;
  private UUID oldHeadId;
  private UUID newHeadId;
  private UUID createdAdminId;
  private String adminBearer;
  private String oldHeadEmail;
  private String newHeadEmail;

  @BeforeEach
  void setUp() {
    UUID adminId = jdbc.query("SELECT id FROM account WHERE role = 'ACCOUNT_ADMIN'",
        (rs, row) -> rs.getObject(1, UUID.class)).stream().findFirst().orElse(null);
    if (adminId == null) {
      adminId = jdbc.queryForObject("""
          INSERT INTO account(email, full_name, role, status, password_hash, activated_at)
          VALUES (?, 'Resident IT Admin', 'ACCOUNT_ADMIN', 'ACTIVE', 'not-a-real-hash', CURRENT_TIMESTAMP)
          RETURNING id
          """, UUID.class, "it-resident-admin-" + UUID.randomUUID() + "@example.invalid");
      createdAdminId = adminId;
    }
    adminBearer = "Bearer " + jwt.issueAccessToken(adminId, "ACCOUNT_ADMIN", UUID.randomUUID(), Instant.now());

    String suffix = UUID.randomUUID().toString().replace("-", "");
    oldHeadEmail = "resident-head-" + suffix + "@example.invalid";
    newHeadEmail = "resident-next-" + suffix + "@example.invalid";
    oldHeadId = insertPerson("Current Head", oldHeadEmail);
    newHeadId = insertPerson("Next Head", newHeadEmail);
    householdId = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    jdbc.update("""
        INSERT INTO household_membership (household_id, person_id, valid_period)
        VALUES (?, ?, daterange(CAST(? AS date), NULL, '[)'))
        """, householdId, oldHeadId, today.minusDays(10));
    jdbc.update("""
        INSERT INTO household_membership (household_id, person_id, valid_period)
        VALUES (?, ?, daterange(CAST(? AS date), NULL, '[)'))
        """, householdId, newHeadId, today.minusDays(10));
    jdbc.update("""
        INSERT INTO household_head_term (household_id, person_id, valid_period)
        VALUES (?, ?, daterange(CAST(? AS date), NULL, '[)'))
        """, householdId, oldHeadId, today.minusDays(10));
    when(activationEmail.sendResidentActivationEmail(any(UUID.class), any(String.class), any(String.class)))
        .thenReturn(true);
  }

  @AfterEach
  void cleanUp() {
    if (householdId != null) {
      jdbc.update("DELETE FROM resident_refresh_session WHERE resident_account_id IN "
          + "(SELECT id FROM resident_account WHERE household_id = ?)", householdId);
      jdbc.update("DELETE FROM resident_account_activation_token WHERE resident_account_id IN "
          + "(SELECT id FROM resident_account WHERE household_id = ?)", householdId);
      jdbc.update("DELETE FROM resident_account WHERE household_id = ?", householdId);
      jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", householdId);
      jdbc.update("DELETE FROM household_membership WHERE household_id = ?", householdId);
      jdbc.update("DELETE FROM household WHERE id = ?", householdId);
    }
    if (oldHeadId != null) jdbc.update("DELETE FROM person WHERE id = ?", oldHeadId);
    if (newHeadId != null) jdbc.update("DELETE FROM person WHERE id = ?", newHeadId);
    if (createdAdminId != null) {
      jdbc.update("DELETE FROM account WHERE id = ?", createdAdminId);
      createdAdminId = null;
    }
  }

  @Test
  void invitationActivationPortalAndHeadTransferRevokeTheFormerRepresentative() {
    invite();
    String oldAccountId = jdbc.queryForObject(
        "SELECT id::text FROM resident_account WHERE household_id = ?", String.class, householdId);
    String oldActivationToken = capturedActivationToken(oldHeadEmail);
    assertThat(call(HttpMethod.POST, "/api/v1/resident/accounts/" + oldAccountId + "/activate", null,
        Map.of("token", oldActivationToken, "newPassword", "ResidentPass1")).getStatusCode())
        .isEqualTo(HttpStatus.OK);

    Map<String, Object> initialSession = login(oldHeadEmail, "ResidentPass1");
    String initialBearer = "Bearer " + initialSession.get("accessToken");
    ResponseEntity<Map<String, Object>> oldPortal =
        call(HttpMethod.GET, "/api/v1/resident/portal", initialBearer, null);
    assertThat(oldPortal.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(oldPortal.getBody()).containsEntry("householdId", householdId.toString())
        .containsEntry("representativeName", "Current Head");
    assertThat(oldPortal.getBody().toString()).doesNotContain(oldHeadEmail, newHeadEmail);

    ResponseEntity<Map<String, Object>> rotatedSession = call(HttpMethod.POST, "/api/v1/resident/auth/refresh", null,
        Map.of("refreshToken", initialSession.get("refreshToken")));
    assertThat(rotatedSession.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(rotatedSession.getBody().get("refreshToken")).isNotEqualTo(initialSession.get("refreshToken"));
    assertThat(call(HttpMethod.GET, "/api/v1/resident/portal", initialBearer, null).getStatusCode())
        .isEqualTo(HttpStatus.OK);
    assertThat(call(HttpMethod.POST, "/api/v1/resident/auth/refresh", null,
        Map.of("refreshToken", initialSession.get("refreshToken"))).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(call(HttpMethod.GET, "/api/v1/resident/portal", initialBearer, null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);

    Map<String, Object> currentSession = login(oldHeadEmail, "ResidentPass1");
    String oldResidentBearer = "Bearer " + currentSession.get("accessToken");
    assertThat(call(HttpMethod.GET, "/api/v1/resident/portal", oldResidentBearer, null).getStatusCode())
        .isEqualTo(HttpStatus.OK);
    assertThat(call(HttpMethod.GET, "/api/v1/resident/portal", adminBearer, null).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(call(HttpMethod.GET, "/api/v1/households/" + householdId + "/resident-account",
        oldResidentBearer, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

    ResponseEntity<Map<String, Object>> transfer = call(HttpMethod.POST,
        "/api/v1/households/" + householdId + "/head/transfer", adminBearer,
        Map.of("newHeadPersonId", newHeadId, "effectiveDate", today.toString()));
    assertThat(transfer.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(call(HttpMethod.GET, "/api/v1/resident/portal", oldResidentBearer, null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);

    Map<String, Object> status =
        call(HttpMethod.GET, "/api/v1/households/" + householdId + "/resident-account", adminBearer, null).getBody();
    assertThat(status).containsEntry("status", "NOT_INVITED").containsEntry("email", newHeadEmail);

    invite();
    String replacementToken = capturedActivationToken(newHeadEmail);
    assertThat(jdbc.queryForObject("SELECT id::text FROM resident_account WHERE household_id = ?",
        String.class, householdId)).isEqualTo(oldAccountId);
    assertThat(replacementToken).isNotEqualTo(oldActivationToken);
    assertThat(call(HttpMethod.POST, "/api/v1/resident/accounts/" + oldAccountId + "/activate", null,
        Map.of("token", oldActivationToken, "newPassword", "ResidentPass2")).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(call(HttpMethod.POST, "/api/v1/resident/accounts/" + oldAccountId + "/activate", null,
        Map.of("token", replacementToken, "newPassword", "ResidentPass2")).getStatusCode())
        .isEqualTo(HttpStatus.OK);

    Map<String, Object> newSession = login(newHeadEmail, "ResidentPass2");
    ResponseEntity<Map<String, Object>> newPortal =
        call(HttpMethod.GET, "/api/v1/resident/portal", "Bearer " + newSession.get("accessToken"), null);
    assertThat(newPortal.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(newPortal.getBody()).containsEntry("representativeName", "Next Head");
    assertThat(call(HttpMethod.POST, "/api/v1/resident/auth/logout",
        "Bearer " + newSession.get("accessToken"), null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(call(HttpMethod.GET, "/api/v1/resident/portal",
        "Bearer " + newSession.get("accessToken"), null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  private Map<String, Object> invite() {
    ResponseEntity<Map<String, Object>> response = call(HttpMethod.POST,
        "/api/v1/households/" + householdId + "/resident-account/invitation", adminBearer, null);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).containsEntry("status", "PENDING_ACTIVATION")
        .containsEntry("activationEmailSent", true);
    return response.getBody();
  }

  private String capturedActivationToken(String email) {
    ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
    verify(activationEmail).sendResidentActivationEmail(any(UUID.class), eq(email), token.capture());
    return token.getValue();
  }

  private Map<String, Object> login(String email, String password) {
    ResponseEntity<Map<String, Object>> response =
        call(HttpMethod.POST, "/api/v1/resident/auth", null, Map.of("email", email, "password", password));
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private UUID insertPerson(String name, String email) {
    String nationalId = String.format("%012d",
        Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000_000L));
    return jdbc.queryForObject("""
        INSERT INTO person (full_name, search_name, email, national_id)
        VALUES (?, ?, ?, ?) RETURNING id
        """, UUID.class, name, name.toLowerCase(), email, nationalId);
  }

  private HttpEntity<Object> as(String bearer, Object body) {
    HttpHeaders headers = new HttpHeaders();
    if (bearer != null) headers.set("Authorization", bearer);
    return new HttpEntity<>(body, headers);
  }

  @SuppressWarnings("unchecked")
  private ResponseEntity<Map<String, Object>> call(HttpMethod method, String path, String bearer, Object body) {
    return (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
        rest.exchange(path, method, as(bearer, body), Map.class);
  }
}
