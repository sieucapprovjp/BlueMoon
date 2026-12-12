package vn.bluemoon.person;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.util.UriComponentsBuilder;
import vn.bluemoon.person.dto.PersonRequest;
import vn.bluemoon.person.dto.PersonResponse;
import vn.bluemoon.testsupport.StaffBearerTestConfig;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(StaffBearerTestConfig.class)
class PersonIT {

  /**
   * Run-scoped synthetic national-ID prefix. Ids generated here start with `98`, which keeps them
   * recognisable as test data, and cleanup removes only rows created by this run. A blanket
   * {@code deleteAll()} would wipe local demo data and fail once other slices hold foreign keys
   * to {@code person}.
   */
  private static final String RUN_PREFIX =
      String.format("98%06d", ThreadLocalRandom.current().nextInt(1_000_000));

  private static final AtomicInteger SEQUENCE = new AtomicInteger();

  @Autowired
  private TestRestTemplate restTemplate;

  @Autowired
  private JdbcTemplate jdbc;

  @AfterEach
  void cleanUp() {
    jdbc.update("DELETE FROM person WHERE national_id LIKE ?", RUN_PREFIX + "%");
  }

  /** 12 digits: the 8-digit run prefix plus a per-test sequence number. */
  private static String nextNationalId() {
    return RUN_PREFIX + String.format("%04d", SEQUENCE.incrementAndGet());
  }

  @Test
  void shouldPerformFullPersonLifecycleAndDiacriticsSearch() {
    // 1. Tạo cư dân có dấu đầy đủ ("Nguyễn Văn Ắt")
    PersonRequest request = new PersonRequest(
        "Nguyễn Văn Ắt",
        "MALE",
        "0987654321",
        "nguyenvanat@example.com",
        nextNationalId()
    );

    ResponseEntity<PersonResponse> createResponse = restTemplate.postForEntity(
        "/api/v1/people", request, PersonResponse.class
    );

    assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(createResponse.getBody()).isNotNull();
    UUID personId = createResponse.getBody().id();
    assertThat(personId.version()).isEqualTo(7);
    assertThat(createResponse.getBody().fullName()).isEqualTo("Nguyễn Văn Ắt");

    // 2. Tìm kiếm không dấu ("nguyen van a")
    ResponseEntity<String> searchResponse = restTemplate.getForEntity(
        "/api/v1/people?q=nguyen van a", String.class
    );
    assertThat(searchResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(searchResponse.getBody()).contains("Nguyễn Văn Ắt");

    // 3. Archive (Lưu trữ) cư dân
    ResponseEntity<PersonResponse> archiveResponse = restTemplate.postForEntity(
        "/api/v1/people/" + personId + "/archive", null, PersonResponse.class
    );
    assertThat(archiveResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(archiveResponse.getBody().archivedAt()).isNotNull();

    // 4. Restore (Khôi phục) cư dân
    ResponseEntity<PersonResponse> restoreResponse = restTemplate.postForEntity(
        "/api/v1/people/" + personId + "/restore", null, PersonResponse.class
    );
    assertThat(restoreResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(restoreResponse.getBody().archivedAt()).isNull();
  }

  @Test
  void shouldReturn422WhenSortFieldIsUnsupported() {
    ResponseEntity<String> response = restTemplate.getForEntity(
        "/api/v1/people?sort=bogus,asc", String.class
    );

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(response.getBody()).contains("VALIDATION_FAILED");
  }

  @Test
  void shouldReturn422WhenStatusFilterIsUnsupported() {
    ResponseEntity<String> response = restTemplate.getForEntity(
        "/api/v1/people?status=FOO", String.class
    );

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(response.getBody()).contains("VALIDATION_FAILED");
  }

  @Test
  void shouldReturn422WhenPageSizeIsOutsideTheDocumentedRange() {
    ResponseEntity<String> response = restTemplate.getForEntity(
        "/api/v1/people?size=101", String.class
    );

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(response.getBody()).contains("VALIDATION_FAILED");
  }

  @Test
  void shouldTrimRequestFieldsAndLowercaseEmailOnCreate() {
    // Khoảng trắng thừa phải được chuẩn hoá thay vì văng DB CHECK (409)
    PersonRequest request = new PersonRequest(
        "  Trần Thị B  ",
        "FEMALE",
        " 0912345678 ",
        " A@Example.COM ",
        nextNationalId()
    );

    ResponseEntity<PersonResponse> createResponse = restTemplate.postForEntity(
        "/api/v1/people", request, PersonResponse.class
    );

    assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(createResponse.getBody()).isNotNull();
    assertThat(createResponse.getBody().fullName()).isEqualTo("Trần Thị B");
    assertThat(createResponse.getBody().phone()).isEqualTo("0912345678");
    assertThat(createResponse.getBody().email()).isEqualTo("a@example.com");
  }

  @Test
  void shouldTreatLikeWildcardsAsLiteralCharactersInSearch() {
    PersonRequest request = new PersonRequest(
        "Nguyễn Văn Ắt",
        "MALE",
        "0987654321",
        "nguyenvanat@example.com",
        nextNationalId()
    );
    ResponseEntity<PersonResponse> createResponse = restTemplate.postForEntity(
        "/api/v1/people", request, PersonResponse.class
    );
    assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

    // q=% (ký tự wildcard) phải được escape, không được khớp mọi người
    URI uri = UriComponentsBuilder.fromUriString("/api/v1/people")
        .queryParam("q", "%")
        .encode()
        .build()
        .toUri();
    ResponseEntity<String> response = restTemplate.getForEntity(uri, String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).contains("\"items\":[]");
  }

  @Test
  void shouldNotMatchEveryPersonWhenSearchNormalizesToAnEmptyString() {
    PersonRequest request = new PersonRequest(
        "Nguyễn Văn Ắt",
        "MALE",
        "0987654321",
        "nguyenvanat@example.com",
        nextNationalId()
    );
    assertThat(restTemplate.postForEntity("/api/v1/people", request, PersonResponse.class)
        .getStatusCode()).isEqualTo(HttpStatus.CREATED);

    // Chỉ có dấu kết hợp: isBlank() = false nhưng normalize() = "" nên không được khớp tất cả
    URI uri = UriComponentsBuilder.fromUriString("/api/v1/people")
        .queryParam("q", "\u0301")
        .encode()
        .build()
        .toUri();
    ResponseEntity<String> response = restTemplate.getForEntity(uri, String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).contains("\"items\":[]");
  }
}
