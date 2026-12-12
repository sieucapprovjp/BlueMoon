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
import vn.bluemoon.temporaryrecord.dto.TemporaryAbsenceRegistrationRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryAbsenceUpdateRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordEndRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordFilter;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordListResponse;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordResponse;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordService;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordType;

@RestController
@RequestMapping("/api/v1/temporary-absences")
@Tag(name = "Temporary Absences")
public class TemporaryAbsenceController {
  private final TemporaryRecordService service;

  public TemporaryAbsenceController(TemporaryRecordService service) { this.service = service; }

  @GetMapping
  @Operation(operationId = "listTemporaryAbsences", summary = "List temporary absences")
  public TemporaryRecordListResponse list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) UUID personId,
      @RequestParam(required = false) UUID householdId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
    return service.list(TemporaryRecordType.ABSENCE,
        new TemporaryRecordFilter(page, size, sort, personId, householdId, status, dateFrom, dateTo));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(operationId = "registerTemporaryAbsence", summary = "Register temporary absence")
  public TemporaryRecordResponse register(@Valid @RequestBody TemporaryAbsenceRegistrationRequest request) {
    return service.registerAbsence(request);
  }

  @PatchMapping("/{id}")
  @Operation(operationId = "updateTemporaryAbsence", summary = "Edit a registered temporary absence")
  public TemporaryRecordResponse update(@PathVariable UUID id, @Valid @RequestBody TemporaryAbsenceUpdateRequest request) {
    return service.update(TemporaryRecordType.ABSENCE, id, request);
  }

  @PostMapping("/{id}/end")
  @Operation(operationId = "endTemporaryAbsence", summary = "End temporary absence")
  public TemporaryRecordResponse end(@PathVariable UUID id, @Valid @RequestBody TemporaryRecordEndRequest request) {
    return service.end(TemporaryRecordType.ABSENCE, id, request.actualEndDate);
  }

  @PostMapping("/{id}/cancel")
  @Operation(operationId = "cancelTemporaryAbsence", summary = "Cancel temporary absence")
  public TemporaryRecordResponse cancel(@PathVariable UUID id) {
    return service.cancel(TemporaryRecordType.ABSENCE, id);
  }
}
