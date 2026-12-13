package vn.bluemoon.household.controller;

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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.common.dto.PageMetadata;
import vn.bluemoon.household.dto.ClosedHouseholdMemberResponse;
import vn.bluemoon.household.dto.HouseholdCloseRequest;
import vn.bluemoon.household.dto.HouseholdCreateRequest;
import vn.bluemoon.household.dto.HouseholdDetailResponse;
import vn.bluemoon.household.dto.HouseholdFilter;
import vn.bluemoon.household.dto.HouseholdHeadTermResponse;
import vn.bluemoon.household.dto.HouseholdHeadTransferRequest;
import vn.bluemoon.household.dto.HouseholdListResponse;
import vn.bluemoon.household.dto.HouseholdMemberAddRequest;
import vn.bluemoon.household.dto.HouseholdMemberEndRequest;
import vn.bluemoon.household.dto.HouseholdMemberFilter;
import vn.bluemoon.household.dto.HouseholdMemberListResponse;
import vn.bluemoon.household.dto.HouseholdMemberResponse;
import vn.bluemoon.household.entity.Household;
import vn.bluemoon.household.service.HouseholdService;
import vn.bluemoon.household.dto.HouseholdMemberListResponse;

@RestController
@RequestMapping("/api/v1/households")
@Tag(name = "Households")
public class HouseholdController {

  private final HouseholdService service;

  public HouseholdController(HouseholdService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listHouseholds", summary = "List households with pagination and filters")
  public ResponseEntity<HouseholdListResponse> list(
      @ParameterObject HouseholdFilter filter,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable
  ) {
    Page<Household> page = service.list(filter, pageable);
    List<HouseholdDetailResponse> items = page.getContent().stream()
        .map(h -> service.getById(h.getId()))
        .toList();
    PageMetadata metadata = new PageMetadata(
        page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    return ResponseEntity.ok(new HouseholdListResponse(items, metadata));
  }

  @PostMapping
  @Operation(operationId = "createHousehold", summary = "Create a household with head and initial members")
  public ResponseEntity<HouseholdDetailResponse> create(
      @Valid @RequestBody HouseholdCreateRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getHousehold", summary = "Get household details by ID")
  public ResponseEntity<HouseholdDetailResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.getById(id));
  }

  @GetMapping("/{id}/members")
  @Operation(operationId = "listHouseholdMembers", summary = "List household membership history")
  public ResponseEntity<HouseholdMemberListResponse> listMembers(
      @PathVariable UUID id,
      @ParameterObject HouseholdMemberFilter filter,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable
  ) {
    HouseholdMemberListResponse response = service.listMembers(
        id,
        filter.status(),
        filter.personId(),
        filter.dateFrom(),
        filter.dateTo(),
        pageable.getPageNumber(),
        pageable.getPageSize());
    return ResponseEntity.ok(response);
  }

  @PostMapping("/{id}/members")
  @Operation(operationId = "addHouseholdMember", summary = "Add or transfer a member into a household")
  public ResponseEntity<HouseholdMemberResponse> addMember(
      @PathVariable UUID id,
      @Valid @RequestBody HouseholdMemberAddRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.addMember(id, request));
  }

  @PostMapping("/{id}/members/{memberId}/end")
  @Operation(operationId = "endHouseholdMember", summary = "End a household membership period")
  public ResponseEntity<ClosedHouseholdMemberResponse> endMember(
      @PathVariable UUID id,
      @PathVariable UUID memberId,
      @Valid @RequestBody HouseholdMemberEndRequest request) {
    return ResponseEntity.ok(service.endMember(id, memberId, request));
  }

  @GetMapping("/{id}/head-history")
  @Operation(operationId = "listHouseholdHeadHistory", summary = "List household head history")
  public ResponseEntity<List<HouseholdHeadTermResponse>> headHistory(@PathVariable UUID id) {
    return ResponseEntity.ok(service.headHistory(id));
  }

  @PostMapping("/{id}/head/transfer")
  @Operation(operationId = "transferHouseholdHead", summary = "Transfer household headship")
  public ResponseEntity<HouseholdHeadTermResponse> transferHead(
      @PathVariable UUID id,
      @Valid @RequestBody HouseholdHeadTransferRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.transferHead(id, request));
  }

  @PostMapping("/{id}/close")
  @Operation(operationId = "closeHousehold", summary = "Close a household")
  public ResponseEntity<HouseholdDetailResponse> close(
      @PathVariable UUID id,
      @Valid @RequestBody HouseholdCloseRequest request) {
    return ResponseEntity.ok(service.close(id, request));
  }
}