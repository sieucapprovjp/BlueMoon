package vn.bluemoon.fee.utility.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.fee.billing.dto.ChargeVoidRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeCreateRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeListResponse;
import vn.bluemoon.fee.utility.dto.UtilityNoticeReplaceRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeResponse;
import vn.bluemoon.fee.utility.service.UtilityNoticeService;

@RestController
@RequestMapping("/api/v1/utility-notices")
@Tag(name = "Utility Notices")
public class UtilityNoticeController {
  private final UtilityNoticeService service;

  public UtilityNoticeController(UtilityNoticeService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listUtilityNotices", summary = "List utility notices")
  public ResponseEntity<UtilityNoticeListResponse> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate serviceMonth,
      @RequestParam(required = false) String utilityType,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) UUID apartmentId,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(serviceMonth, utilityType, status, apartmentId, pageable));
  }

  @PostMapping
  @Operation(operationId = "createUtilityNotice", summary = "Record a provider utility notice")
  public ResponseEntity<UtilityNoticeResponse> create(@Valid @RequestBody UtilityNoticeCreateRequest request) {
    UtilityNoticeService.Posting posting = service.create(request);
    return ResponseEntity.status(posting.created() ? HttpStatus.CREATED : HttpStatus.OK).body(posting.notice());
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getUtilityNotice", summary = "Get one utility notice")
  public ResponseEntity<UtilityNoticeResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }

  @PostMapping("/{id}/void")
  @Operation(operationId = "voidUtilityNotice", summary = "Void a notice and its charge")
  public ResponseEntity<UtilityNoticeResponse> voidNotice(@PathVariable UUID id,
      @Valid @RequestBody ChargeVoidRequest request) {
    return ResponseEntity.ok(service.voidNotice(id, request.getReason()));
  }

  @PostMapping("/{id}/replace")
  @Operation(operationId = "replaceUtilityNotice", summary = "Replace a utility notice and its charge")
  public ResponseEntity<UtilityNoticeResponse> replace(@PathVariable UUID id,
      @Valid @RequestBody UtilityNoticeReplaceRequest request) {
    UtilityNoticeService.Posting posting = service.replace(id, request);
    return ResponseEntity.status(posting.created() ? HttpStatus.CREATED : HttpStatus.OK).body(posting.notice());
  }
}
