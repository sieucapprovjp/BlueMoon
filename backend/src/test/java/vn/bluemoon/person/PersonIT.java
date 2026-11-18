package vn.bluemoon.person;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import vn.bluemoon.person.dto.PersonRequest;
import vn.bluemoon.person.dto.PersonResponse;
import vn.bluemoon.person.repository.PersonRepository;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class PersonIT {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private PersonRepository personRepository;

    private final String testNationalId = "9999" + System.currentTimeMillis() % 100000000L;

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
}