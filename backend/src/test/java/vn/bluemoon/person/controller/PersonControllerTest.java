package vn.bluemoon.person.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.SecurityConfig;
import vn.bluemoon.person.dto.PersonFilter;
import vn.bluemoon.person.dto.PersonRequest;
import vn.bluemoon.person.entity.Person;
import vn.bluemoon.person.service.PersonConflictException;
import vn.bluemoon.person.service.PersonInvalidQueryException;
import vn.bluemoon.person.service.PersonNotFoundException;
import vn.bluemoon.person.service.PersonService;

@WithMockUser(roles = "STAFF")
@WebMvcTest(
    controllers = PersonController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = {
        "FRONTEND_ORIGIN=http://localhost:5173",
        "springdoc.api-docs.enabled=false"
    }
)
@Import({SecurityConfig.class, ApiExceptionHandler.class})
class PersonControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @MockitoBean
  private PersonService personService;

  @Test
  void shouldCreatePersonSuccessfully() throws Exception {
    PersonRequest request = new PersonRequest("Nguyen Van A", "MALE", "0912345678", "a@example.com", "001092001234");
    Person person = new Person();
    person.setId(UUID.randomUUID());
    person.setFullName("Nguyen Van A");

    when(personService.createPerson(any(PersonRequest.class))).thenReturn(person);

    mockMvc.perform(post("/api/v1/people")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.fullName").value("Nguyen Van A"));
  }

  @Test
  void shouldReturnConflictWhenNationalIdExists() throws Exception {
    PersonRequest request = new PersonRequest("Nguyen Van A", "MALE", "0912345678", "a@example.com", "001092001234");

    when(personService.createPerson(any(PersonRequest.class)))
        .thenThrow(new PersonConflictException("National ID already exists"));

    mockMvc.perform(post("/api/v1/people")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("DATA_CONFLICT"));
  }

  @Test
  void shouldReturnValidationFailedWhenFieldsAreInvalid() throws Exception {
    // fullName rỗng, nationalId sai định dạng (không phải 12 số)
    PersonRequest request = new PersonRequest("", "MALE", "0912345678", "invalid-email", "123");

    mockMvc.perform(post("/api/v1/people")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }

  @Test
  void shouldReturnValidationFailedWhenGenderIsInvalid() throws Exception {
    PersonRequest request = new PersonRequest("Nguyen Van A", "ABC", "0912345678", "a@example.com", "001092001234");

    mockMvc.perform(post("/api/v1/people")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }

  @Test
  void shouldReturnValidationFailedWhenSortFieldIsUnsupported() throws Exception {
    when(personService.listPeople(any(PersonFilter.class), any(Pageable.class)))
        .thenThrow(new PersonInvalidQueryException("Unsupported sort field: bogus"));

    mockMvc.perform(get("/api/v1/people").param("sort", "bogus,asc"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
  }

  @Test
  void shouldReturnNotFoundWhenPersonDoesNotExist() throws Exception {
    UUID id = UUID.randomUUID();
    when(personService.getPersonById(eq(id))).thenThrow(new PersonNotFoundException(id));

    mockMvc.perform(get("/api/v1/people/" + id))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
  }
}
