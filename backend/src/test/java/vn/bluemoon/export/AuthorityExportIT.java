package vn.bluemoon.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

/** FR-RES-007 CSV exports against PostgreSQL 18: content, privacy of the columns, filters and limits. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class AuthorityExportIT {
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
  private final List<UUID> people = new ArrayList<>();
  private UUID head;
  private UUID member;
  private UUID guest;
  private UUID apartment;
  private UUID household;
  private String code;

  @BeforeEach
  void fixture() {
    code = "EX" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    head = person("Trưởng Hộ", "MALE");
    member = person("Thành Viên", "FEMALE");
    guest = person("Khách Tạm Trú", "OTHER");
    apartment = jdbc.queryForObject(
        "INSERT INTO apartment(code, floor, area_square_meters) VALUES (?, 2, 60) RETURNING id", UUID.class, code);
    household = jdbc.queryForObject("INSERT INTO household DEFAULT VALUES RETURNING id", UUID.class);
    LocalDate since = today.minusDays(90);
    for (UUID person : List.of(head, member)) {
      jdbc.update("INSERT INTO household_membership(household_id, person_id, valid_period) "
          + "VALUES (?, ?, daterange(?, NULL, '[)'))", household, person, since);
    }
    jdbc.update("INSERT INTO household_head_term(household_id, person_id, valid_period) "
        + "VALUES (?, ?, daterange(?, NULL, '[)'))", household, head, since);
    jdbc.update("INSERT INTO household_occupancy(apartment_id, household_id, occupancy_type, valid_period) "
        + "VALUES (?, ?, 'TENANT', daterange(?, NULL, '[)'))", apartment, household, since);
  }

  @AfterEach
  void cleanUp() {
    jdbc.update("DELETE FROM temporary_residence WHERE household_id = ?", household);
    jdbc.update("DELETE FROM temporary_absence WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household_head_term WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household_membership WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household_occupancy WHERE household_id = ?", household);
    jdbc.update("DELETE FROM household WHERE id = ?", household);
    jdbc.update("DELETE FROM apartment WHERE id = ?", apartment);
    for (UUID id : people) jdbc.update("DELETE FROM person WHERE id = ?", id);
  }

  @Test
  void exportsTheRosterWithHeadshipAbsenceAndTemporaryResidents() {
    register("temporary-absences", Map.of("personId", member, "householdId", household,
        "startDate", today.minusDays(3).toString(), "expectedEndDate", today.plusDays(10).toString(),
        "destination", "Đà Nẵng", "reason", "Công tác"));
    register("temporary-residences", Map.of("personId", guest, "householdId", household, "apartmentId", apartment,
        "startDate", today.minusDays(1).toString(), "expectedEndDate", today.plusDays(20).toString(),
        "previousLocation", "Huế", "reason", "Thăm thân"));

    ResponseEntity<byte[]> response = http.getForEntity("/api/v1/households/export", byte[].class);
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(response.getHeaders().getContentType().toString()).startsWith("text/csv");
    assertThat(response.getHeaders().getFirst("Content-Disposition")).contains("attachment").contains("residents.csv");
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    byte[] body = response.getBody();
    assertThat(body).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);

    List<String> lines = lines(body);
    assertThat(lines.get(0)).isEqualTo("Loại cư trú,Họ và tên,Giới tính,CCCD,Số điện thoại,Căn hộ,Mã hộ,Chủ hộ,"
        + "Hiện trạng,Từ ngày,Đến ngày (dự kiến)");
    String headRow = row(lines, "Trưởng Hộ");
    assertThat(headRow).startsWith("Thường trú,Trưởng Hộ,Nam,").contains("," + code + ",").contains(",Có,Có mặt,");
    String memberRow = row(lines, "Thành Viên");
    assertThat(memberRow).contains(",Nữ,").contains(",Không,Tạm vắng,");
    String guestRow = row(lines, "Khách Tạm Trú");
    assertThat(guestRow).startsWith("Tạm trú,Khách Tạm Trú,Khác,").contains(today.plusDays(20).toString());

    // A date before anyone lived there lists none of them.
    ResponseEntity<byte[]> earlier = http.getForEntity(
        "/api/v1/households/export?asOf=" + today.minusDays(400), byte[].class);
    assertThat(String.join("\n", lines(earlier.getBody()))).doesNotContain("Trưởng Hộ");
  }

  @Test
  void exportsTemporaryRecordsWithFiltersAndNeutralizesFormulas() {
    register("temporary-absences", Map.of("personId", member, "householdId", household,
        "startDate", today.minusDays(3).toString(), "expectedEndDate", today.plusDays(10).toString(),
        "destination", "Hà Nội", "reason", "=HYPERLINK(\"http://evil\")"));
    JsonNode cancelled = register("temporary-absences", Map.of("personId", head, "householdId", household,
        "startDate", today.plusDays(30).toString(), "expectedEndDate", today.plusDays(40).toString(),
        "destination", "Cần Thơ", "reason", "Du lịch"));
    http.postForEntity("/api/v1/temporary-absences/" + cancelled.get("id").asText() + "/cancel", null, JsonNode.class);

    List<String> byDefault = lines(http.getForEntity(
        "/api/v1/temporary-absences/export?householdId=" + household, byte[].class).getBody());
    assertThat(byDefault).hasSize(2);
    assertThat(byDefault.get(1)).contains("Thành Viên").contains("Đang hiệu lực").contains("Hà Nội")
        .contains("'=HYPERLINK").doesNotContain("Cần Thơ");

    List<String> cancelledOnly = lines(http.getForEntity(
        "/api/v1/temporary-absences/export?householdId=" + household + "&status=CANCELLED", byte[].class).getBody());
    assertThat(cancelledOnly).hasSize(2);
    assertThat(cancelledOnly.get(1)).contains("Cần Thơ").contains("Đã hủy");

    List<String> otherPerson = lines(http.getForEntity(
        "/api/v1/temporary-absences/export?personId=" + head, byte[].class).getBody());
    assertThat(otherPerson).hasSize(1);
  }

  @Test
  void rejectsBadFiltersAndAnonymousCallers() {
    assertError("/api/v1/temporary-absences/export?status=BOGUS");
    assertError("/api/v1/temporary-residences/export?dateFrom=" + today + "&dateTo=" + today);
    assertThat(http.exchange("/api/v1/households/export?asOf=not-a-date", HttpMethod.GET, HttpEntity.EMPTY,
        JsonNode.class).getStatusCode().value()).isEqualTo(400);

    var anonymous = new org.springframework.web.client.RestTemplate();
    int status;
    try {
      status = anonymous.getForEntity(http.getRootUri() + "/api/v1/households/export", String.class)
          .getStatusCode().value();
    } catch (org.springframework.web.client.HttpClientErrorException ex) {
      status = ex.getStatusCode().value();
    }
    assertThat(status).isEqualTo(401);
  }

  private void assertError(String path) {
    ResponseEntity<JsonNode> response = http.getForEntity(path, JsonNode.class);
    assertThat(response.getStatusCode().value()).as(path).isEqualTo(422);
    assertThat(response.getBody().get("error").get("code").asText()).isEqualTo("VALIDATION_FAILED");
  }

  private JsonNode register(String kind, Map<String, Object> body) {
    ResponseEntity<JsonNode> response = http.postForEntity("/api/v1/" + kind, body, JsonNode.class);
    assertThat(response.getStatusCode().value()).as(response.toString()).isEqualTo(201);
    return response.getBody();
  }

  private UUID person(String name, String gender) {
    String token = UUID.randomUUID().toString().replace("-", "");
    String nationalId = String.format(Locale.ROOT, "%012d",
        Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000_000L));
    UUID id = jdbc.queryForObject("INSERT INTO person(full_name, search_name, gender, email, national_id) "
        + "VALUES (?, lower(?), ?, ?, ?) RETURNING id", UUID.class, name, name, gender,
        "ex-" + token + "@example.invalid", nationalId);
    people.add(id);
    return id;
  }

  private static List<String> lines(byte[] body) {
    String text = new String(body, 3, body.length - 3, StandardCharsets.UTF_8);
    return List.of(text.split("\r\n"));
  }

  private static String row(List<String> lines, String name) {
    return lines.stream().filter(line -> line.contains("," + name + ",")).findFirst().orElseThrow();
  }
}
