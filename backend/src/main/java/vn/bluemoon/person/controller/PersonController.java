package vn.bluemoon.person.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.common.dto.PageMetadata;
import vn.bluemoon.person.dto.PersonFilter;
import vn.bluemoon.person.dto.PersonListResponse;
import vn.bluemoon.person.dto.PersonRequest;
import vn.bluemoon.person.dto.PersonResponse;
import vn.bluemoon.person.entity.Person;
import vn.bluemoon.person.service.PersonService;

@RestController
@RequestMapping("/api/v1/people")
@Tag(name = "People")
public class PersonController {

  private final PersonService personService;

  public PersonController(PersonService personService) {
    this.personService = personService;
  }

  @GetMapping
  @Operation(operationId = "listPeople", summary = "List people with pagination and filters")
  public ResponseEntity<PersonListResponse> listPeople(
      @ParameterObject PersonFilter filter,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable
  ) {
    Page<Person> personPage = personService.listPeople(filter, pageable);

    PageMetadata pageMetadata = new PageMetadata(
        personPage.getNumber(),
        personPage.getSize(),
        personPage.getTotalElements(),
        personPage.getTotalPages()
    );

    List<PersonResponse> items = personPage.getContent().stream()
        .map(PersonResponse::from)
        .toList();

    return ResponseEntity.ok(new PersonListResponse(items, pageMetadata));
  }

  @PostMapping
  @Operation(operationId = "createPerson", summary = "Create a new person")
  public ResponseEntity<PersonResponse> createPerson(@Valid @RequestBody PersonRequest request) {
    Person createdPerson = personService.createPerson(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(PersonResponse.from(createdPerson));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getPerson", summary = "Get person by ID")
  public ResponseEntity<PersonResponse> getPerson(@PathVariable UUID id) {
    Person person = personService.getPersonById(id);
    return ResponseEntity.ok(PersonResponse.from(person));
  }

  @PatchMapping("/{id}")
  @Operation(operationId = "updatePerson", summary = "Update person details")
  public ResponseEntity<PersonResponse> updatePerson(
      @PathVariable UUID id,
      @Valid @RequestBody PersonRequest request
  ) {
    Person updatedPerson = personService.updatePerson(id, request);
    return ResponseEntity.ok(PersonResponse.from(updatedPerson));
  }

  @PostMapping("/{id}/archive")
  @Operation(operationId = "archivePerson", summary = "Archive a person")
  public ResponseEntity<PersonResponse> archivePerson(@PathVariable UUID id) {
    Person archivedPerson = personService.archivePerson(id);
    return ResponseEntity.ok(PersonResponse.from(archivedPerson));
  }

  @PostMapping("/{id}/restore")
  @Operation(operationId = "restorePerson", summary = "Restore an archived person")
  public ResponseEntity<PersonResponse> restorePerson(@PathVariable UUID id) {
    Person restoredPerson = personService.restorePerson(id);
    return ResponseEntity.ok(PersonResponse.from(restoredPerson));
  }
}
