package vn.bluemoon.temporaryrecord.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.temporaryrecord.dto.TemporaryResidenceRegistrationRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryResidenceUpdateRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordEndRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordFilter;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordListResponse;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordResponse;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordService;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordType;

@RestController
@RequestMapping("/api/v1/temporary-residences")
@Tag(name = "Temporary Residences")
public class TemporaryResidenceController {
  private final TemporaryRecordService service;

  public TemporaryResidenceController(TemporaryRecordService service) { this.service = service; }

  @GetMapping
  @Operation(operationId = "listTemporaryResidences", summary = "List temporary residences")
  public TemporaryRecordListResponse list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) UUID personId,
      @RequestParam(required = false) UUID householdId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
    return service.list(TemporaryRecordType.RESIDENCE,
        new TemporaryRecordFilter(page, size, sort, personId, householdId, status, dateFrom, dateTo));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(operationId = "registerTemporaryResidence", summary = "Register temporary residence")
  public TemporaryRecordResponse register(@Valid @RequestBody TemporaryResidenceRegistrationRequest request) {
    return service.registerResidence(request);
  }

  @PatchMapping("/{id}")
  @Operation(operationId = "updateTemporaryResidence", summary = "Edit a registered temporary residence")
  public TemporaryRecordResponse update(@PathVariable UUID id, @Valid @RequestBody TemporaryResidenceUpdateRequest request) {
    return service.update(TemporaryRecordType.RESIDENCE, id, request);
  }

  @PostMapping("/{id}/end")
  @Operation(operationId = "endTemporaryResidence", summary = "End temporary residence")
  public TemporaryRecordResponse end(@PathVariable UUID id, @Valid @RequestBody TemporaryRecordEndRequest request) {
    return service.end(TemporaryRecordType.RESIDENCE, id, request.actualEndDate);
  }

  @PostMapping("/{id}/cancel")
  @Operation(operationId = "cancelTemporaryResidence", summary = "Cancel temporary residence")
  public TemporaryRecordResponse cancel(@PathVariable UUID id) {
    return service.cancel(TemporaryRecordType.RESIDENCE, id);
  }
}
