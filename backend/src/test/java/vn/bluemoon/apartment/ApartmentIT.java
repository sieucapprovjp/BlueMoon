package vn.bluemoon.apartment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/**
 * End-to-end integration tests against a real local PostgreSQL instance.
 *
 * <p>The Spring context runs in {@code RANDOM_PORT}, so HTTP requests are served on another
 * thread and their database writes are committed independently. Tests are therefore not wrapped
 * in a transaction; instead every test uses a run-scoped code prefix and rows are removed in
 * {@link #cleanUp()}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class ApartmentIT {

  /** Unique per JVM run so repeated or parallel runs never collide on the unique code column. */
  private static final String RUN =
      "IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);

  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;

  // ── helpers ───────────────────────────────────────────────────────

  private static String code(String suffix) {
    return RUN + "_" + suffix;
  }

  private HttpHeaders jsonHeaders() {
    HttpHeaders h = new HttpHeaders();
    h.setContentType(APPLICATION_JSON);
    return h;
  }

  private Map<String, Object> body(ResponseEntity<Map> resp) {
    return resp.getBody();
  }

  @SuppressWarnings("unchecked")
  private String errorCode(ResponseEntity<Map> resp) {
    Map<String, Object> error = (Map<String, Object>) body(resp).get("error");
    return (String) error.get("code");
  }

  private UUID insertRawApartment(String code, short floor, BigDecimal area) {
    return jdbc.queryForObject(
        "INSERT INTO apartment (code, floor, area_square_meters) VALUES (?, ?, ?) RETURNING id",
        UUID.class, code, floor, area);
  }

  @AfterEach
  void cleanUp() {
    jdbc.update("DELETE FROM apartment WHERE code LIKE ?", RUN + "%");
  }

  // ── CREATE ─────────────────────────────────────────────────────────

  @Test
  void create_returns201_withNormalizedCode() {
    String raw = " " + code("C101").toLowerCase(Locale.ROOT) + "  ";
    var req = Map.of("code", raw, "floor", 5, "areaSquareMeters", 80.5);

    ResponseEntity<Map> resp = http.postForEntity("/api/v1/apartments",
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    Map<String, Object> b = body(resp);
    assertThat(b.get("id")).isNotNull();
    assertThat(UUID.fromString(b.get("id").toString()).version()).isEqualTo(7);
    assertThat(b.get("code")).isEqualTo(code("C101"));   // trimmed + uppercased
    assertThat(((Number) b.get("floor")).shortValue()).isEqualTo((short) 5);
    assertThat(new BigDecimal(b.get("areaSquareMeters").toString()))
        .isEqualByComparingTo("80.5");
    assertThat(b.get("createdAt")).isNotNull();
    assertThat(b.get("updatedAt")).isNotNull();
    assertThat(b).doesNotContainKey("retiredAt");         // NON_NULL omission
  }

  @Test
  void create_duplicateCode_returns409() {
    var req = Map.of("code", code("DUP"), "floor", 1, "areaSquareMeters", 50);
    http.postForEntity("/api/v1/apartments", new HttpEntity<>(req, jsonHeaders()), Map.class);

    ResponseEntity<Map> dup = http.postForEntity("/api/v1/apartments",
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(dup.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(errorCode(dup)).isEqualTo("DATA_CONFLICT");
  }

  @Test
  void create_blankCode_returns422() {
    var req = Map.of("code", "", "floor", 1, "areaSquareMeters", 50);
    ResponseEntity<Map> resp = http.postForEntity("/api/v1/apartments",
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(errorCode(resp)).isEqualTo("VALIDATION_FAILED");
  }

  @Test
  void create_floorOutOfRange_returns422() {
    var req = Map.of("code", code("FLOOR"), "floor", 31, "areaSquareMeters", 50);
    ResponseEntity<Map> resp = http.postForEntity("/api/v1/apartments",
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(errorCode(resp)).isEqualTo("VALIDATION_FAILED");
  }

  @Test
  void create_nonPositiveArea_returns422() {
    var req = Map.of("code", code("AREA"), "floor", 1, "areaSquareMeters", 0);
    ResponseEntity<Map> resp = http.postForEntity("/api/v1/apartments",
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(errorCode(resp)).isEqualTo("VALIDATION_FAILED");
  }

  // ── GET BY ID ──────────────────────────────────────────────────────

  @Test
  void getById_existing_returns200() {
    UUID id = insertRawApartment(code("G101"), (short) 3, new BigDecimal("65.0"));

    ResponseEntity<Map> resp = http.getForEntity("/api/v1/apartments/" + id, Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    Map<String, Object> b = body(resp);
    assertThat(b.get("id")).isEqualTo(id.toString());
    assertThat(b.get("code")).isEqualTo(code("G101"));
    assertThat(((Number) b.get("floor")).shortValue()).isEqualTo((short) 3);
  }

  @Test
  void getById_missing_returns404() {
    ResponseEntity<Map> resp = http.getForEntity(
        "/api/v1/apartments/" + UUID.randomUUID(), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(errorCode(resp)).isEqualTo("RESOURCE_NOT_FOUND");
  }

  // ── LIST + FILTERS ─────────────────────────────────────────────────

  @Test
  void list_defaultPagination_returnsPageMetadata() {
    insertRawApartment(code("LIST1"), (short) 1, new BigDecimal("40"));
    insertRawApartment(code("LIST2"), (short) 2, new BigDecimal("60"));

    ResponseEntity<Map> resp = http.getForEntity("/api/v1/apartments", Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    Map<String, Object> page = (Map<String, Object>) body(resp).get("page");
    assertThat(page.get("size")).isEqualTo(20);           // default size
    assertThat(page.get("totalElements")).isInstanceOf(Number.class);
    assertThat(body(resp)).containsKey("items");
  }

  @Test
  void list_filterByFloor_returnsOnlyMatching() {
    insertRawApartment(code("F7A"), (short) 7, new BigDecimal("50"));
    insertRawApartment(code("F7B"), (short) 7, new BigDecimal("55"));
    insertRawApartment(code("F8A"), (short) 8, new BigDecimal("60"));

    ResponseEntity<Map> resp = http.getForEntity("/api/v1/apartments?floor=7", Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    List<Map<String, Object>> items = (List<Map<String, Object>>) body(resp).get("items");
    assertThat(items).allSatisfy(item ->
        assertThat(((Number) item.get("floor")).shortValue()).isEqualTo((short) 7));
  }

  @Test
  void list_filterByCodePartialCaseInsensitive() {
    insertRawApartment(code("PFXA"), (short) 1, new BigDecimal("40"));
    insertRawApartment(code("PFXB"), (short) 1, new BigDecimal("45"));
    insertRawApartment(code("OTHER"), (short) 1, new BigDecimal("50"));

    String query = (RUN + "_pfx").toLowerCase(Locale.ROOT);
    ResponseEntity<Map> resp = http.getForEntity("/api/v1/apartments?code=" + query, Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    List<Map<String, Object>> items = (List<Map<String, Object>>) body(resp).get("items");
    assertThat(items).hasSize(2);
    assertThat(items).allSatisfy(item ->
        assertThat((String) item.get("code")).startsWith(RUN + "_PFX"));
  }

  @Test
  void list_filterByStatusRetired() {
    UUID activeId = insertRawApartment(code("ACTIVE"), (short) 1, new BigDecimal("40"));
    UUID retiredId = insertRawApartment(code("RETIRED"), (short) 2, new BigDecimal("50"));
    jdbc.update("UPDATE apartment SET retired_at = NOW() WHERE id = ?", retiredId);

    ResponseEntity<Map> resp = http.getForEntity("/api/v1/apartments?status=RETIRED", Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    List<Map<String, Object>> items = (List<Map<String, Object>>) body(resp).get("items");
    assertThat(items).anySatisfy(item ->
        assertThat(item.get("id")).isEqualTo(retiredId.toString()));
    assertThat(items).noneSatisfy(item ->
        assertThat(item.get("id")).isEqualTo(activeId.toString()));
  }

  @Test
  void list_filterByMinAndMaxArea() {
    insertRawApartment(code("SMALL"), (short) 1, new BigDecimal("30"));
    insertRawApartment(code("MEDIUM"), (short) 1, new BigDecimal("70"));
    insertRawApartment(code("BIG"), (short) 1, new BigDecimal("120"));

    ResponseEntity<Map> resp = http.getForEntity(
        "/api/v1/apartments?minArea=50&maxArea=100", Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    List<Map<String, Object>> items = (List<Map<String, Object>>) body(resp).get("items");
    assertThat(items).anySatisfy(item ->
        assertThat(item.get("code")).isEqualTo(code("MEDIUM")));
    assertThat(items).noneSatisfy(item ->
        assertThat((String) item.get("code")).isIn(code("SMALL"), code("BIG")));
  }

  // ── UPDATE (PATCH) ─────────────────────────────────────────────────

  @Test
  void update_existing_returns200_withChangedFields() {
    UUID id = insertRawApartment(code("UPD1"), (short) 2, new BigDecimal("50"));

    var req = Map.of("code", code("UPD1X"), "floor", 10, "areaSquareMeters", 99.9);
    ResponseEntity<Map> resp = http.exchange("/api/v1/apartments/" + id, PATCH,
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    Map<String, Object> b = body(resp);
    assertThat(b.get("code")).isEqualTo(code("UPD1X"));
    assertThat(((Number) b.get("floor")).shortValue()).isEqualTo((short) 10);
    assertThat(new BigDecimal(b.get("areaSquareMeters").toString()))
        .isEqualByComparingTo("99.9");
  }

  @Test
  void update_missing_returns404() {
    var req = Map.of("code", code("NONE"), "floor", 1, "areaSquareMeters", 50);
    ResponseEntity<Map> resp = http.exchange("/api/v1/apartments/" + UUID.randomUUID(), PATCH,
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(errorCode(resp)).isEqualTo("RESOURCE_NOT_FOUND");
  }

  @Test
  void update_conflictingCode_returns409() {
    insertRawApartment(code("EXIST"), (short) 1, new BigDecimal("40"));
    UUID targetId = insertRawApartment(code("TARGET"), (short) 2, new BigDecimal("50"));

    var req = Map.of("code", code("EXIST"), "floor", 3, "areaSquareMeters", 60);
    ResponseEntity<Map> resp = http.exchange("/api/v1/apartments/" + targetId, PATCH,
        new HttpEntity<>(req, jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(errorCode(resp)).isEqualTo("DATA_CONFLICT");
  }

  // ── RETIRE ─────────────────────────────────────────────────────────

  @Test
  void retire_activeApartment_returns200_withRetiredAt() {
    UUID id = insertRawApartment(code("RET1"), (short) 4, new BigDecimal("70"));

    ResponseEntity<Map> resp = http.postForEntity(
        "/api/v1/apartments/" + id + "/retire",
        new HttpEntity<>(jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    Map<String, Object> b = body(resp);
    assertThat(b.get("retiredAt")).isNotNull();
  }

  @Test
  void retire_alreadyRetired_returns409() {
    UUID id = insertRawApartment(code("RET2"), (short) 4, new BigDecimal("70"));
    jdbc.update("UPDATE apartment SET retired_at = NOW() WHERE id = ?", id);

    ResponseEntity<Map> resp = http.postForEntity(
        "/api/v1/apartments/" + id + "/retire",
        new HttpEntity<>(jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(errorCode(resp)).isEqualTo("DATA_CONFLICT");
  }

  @Test
  void retire_missing_returns404() {
    ResponseEntity<Map> resp = http.postForEntity(
        "/api/v1/apartments/" + UUID.randomUUID() + "/retire",
        new HttpEntity<>(jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(errorCode(resp)).isEqualTo("RESOURCE_NOT_FOUND");
  }

  // ── RESTORE ────────────────────────────────────────────────────────

  @Test
  void restore_retiredApartment_returns200_withoutRetiredAt() {
    UUID id = insertRawApartment(code("RES1"), (short) 5, new BigDecimal("68"));
    jdbc.update("UPDATE apartment SET retired_at = NOW() WHERE id = ?", id);

    ResponseEntity<Map> resp = http.postForEntity(
        "/api/v1/apartments/" + id + "/restore",
        new HttpEntity<>(jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(body(resp)).doesNotContainKey("retiredAt");   // NON_NULL omission
    assertThat(jdbc.queryForObject(
        "SELECT COUNT(*) FROM apartment WHERE id = ? AND retired_at IS NULL", Integer.class, id))
        .isEqualTo(1);
  }

  @Test
  void restore_activeApartment_returns409() {
    UUID id = insertRawApartment(code("RES2"), (short) 5, new BigDecimal("68"));

    ResponseEntity<Map> resp = http.postForEntity(
        "/api/v1/apartments/" + id + "/restore",
        new HttpEntity<>(jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(errorCode(resp)).isEqualTo("DATA_CONFLICT");
  }

  @Test
  void restore_missing_returns404() {
    ResponseEntity<Map> resp = http.postForEntity(
        "/api/v1/apartments/" + UUID.randomUUID() + "/restore",
        new HttpEntity<>(jsonHeaders()), Map.class);

    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(errorCode(resp)).isEqualTo("RESOURCE_NOT_FOUND");
  }
}
