package vn.bluemoon.person;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.util.UriComponentsBuilder;
import vn.bluemoon.person.dto.PersonRequest;
import vn.bluemoon.person.dto.PersonResponse;
import vn.bluemoon.person.repository.PersonRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class PersonIT {

  @Autowired
  private TestRestTemplate restTemplate;

  @Autowired
  private PersonRepository personRepository;

  // Zero-pad to 8 digits so the ID is always 12 characters (matches ^[0-9]{12}$).
  private final String testNationalId = String.format("9999%08d", System.currentTimeMillis() % 100000000L);

  @AfterEach
  void tearDown() {
    personRepository.deleteAll();
  }

  @Test
  void shouldPerformFullPersonLifecycleAndDiacriticsSearch() {
    // 1. Tạo cư dân có dấu đầy đủ ("Nguyễn Văn Ắt")
    PersonRequest request = new PersonRequest(
        "Nguyễn Văn Ắt",
        "MALE",
        "0987654321",
        "nguyenvanat@example.com",
        testNationalId
    );

    ResponseEntity<PersonResponse> createResponse = restTemplate.postForEntity(
        "/api/v1/people", request, PersonResponse.class
    );

    assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(createResponse.getBody()).isNotNull();
    UUID personId = createResponse.getBody().id();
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
  void shouldTrimPhoneAndLowercaseEmailOnCreate() {
    // Phone/email có khoảng trắng thừa phải được chuẩn hoá thay vì văng DB CHECK (409)
    PersonRequest request = new PersonRequest(
        "Trần Thị B",
        "FEMALE",
        " 0912345678 ",
        " A@Example.COM ",
        testNationalId
    );

    ResponseEntity<PersonResponse> createResponse = restTemplate.postForEntity(
        "/api/v1/people", request, PersonResponse.class
    );

    assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(createResponse.getBody()).isNotNull();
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
        testNationalId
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
}
