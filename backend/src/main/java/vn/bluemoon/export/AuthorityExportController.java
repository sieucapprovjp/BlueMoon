package vn.bluemoon.export;

import io.swagger.v3.oas.annotations.Operation;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** CSV downloads for competent authorities (FR-RES-007). Reachable by ACCOUNT_ADMIN and STAFF. */
@RestController
public class AuthorityExportController {
  private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");
  private final AuthorityExportService service;

  public AuthorityExportController(AuthorityExportService service) {
    this.service = service;
  }

  @GetMapping("/api/v1/households/export")
  @Operation(operationId = "exportResidents", summary = "Download the resident roster as CSV")
  public ResponseEntity<byte[]> residents(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
    return csv("residents", service.residents(asOf));
  }

  @GetMapping("/api/v1/temporary-absences/export")
  @Operation(operationId = "exportTemporaryAbsences", summary = "Download temporary absences as CSV")
  public ResponseEntity<byte[]> absences(
      @RequestParam(required = false) UUID personId,
      @RequestParam(required = false) UUID householdId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
    return csv("temporary-absences",
        service.temporaryRecords(false, personId, householdId, status, dateFrom, dateTo));
  }

  @GetMapping("/api/v1/temporary-residences/export")
  @Operation(operationId = "exportTemporaryResidences", summary = "Download temporary residences as CSV")
  public ResponseEntity<byte[]> residences(
      @RequestParam(required = false) UUID personId,
      @RequestParam(required = false) UUID householdId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
    return csv("temporary-residences",
        service.temporaryRecords(true, personId, householdId, status, dateFrom, dateTo));
  }

  private static ResponseEntity<byte[]> csv(String name, byte[] body) {
    return ResponseEntity.ok()
        .contentType(CSV)
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(name + ".csv").build().toString())
        .body(body);
  }
}
