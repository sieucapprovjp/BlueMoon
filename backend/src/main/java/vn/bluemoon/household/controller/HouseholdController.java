package vn.bluemoon.household.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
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
import vn.bluemoon.household.service.HouseholdService;

@RestController
@RequestMapping("/api/v1/households")
@Tag(name = "Households")
public class HouseholdController {
  private final HouseholdService service;

  public HouseholdController(HouseholdService service) { this.service = service; }

  @GetMapping
  @Operation(operationId = "listHouseholds", summary = "List households")
  public HouseholdListResponse list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) UUID apartmentId,
      @RequestParam(required = false) UUID headPersonId,
      @RequestParam(required = false) UUID memberPersonId) {
    return service.list(new HouseholdFilter(page, size, sort, q, status, apartmentId, headPersonId, memberPersonId));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(operationId = "createHousehold", summary = "Create a household with head and initial members")
  public HouseholdDetailResponse create(@Valid @RequestBody HouseholdCreateRequest request) {
    return service.create(request);
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getHousehold", summary = "Get household details")
  public HouseholdDetailResponse get(@PathVariable UUID id) { return service.get(id); }

  @GetMapping("/{id}/members")
  @Operation(operationId = "listHouseholdMembers", summary = "List household membership history")
  public HouseholdMemberListResponse listMembers(@PathVariable UUID id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) UUID personId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
    return service.listMembers(id, new HouseholdMemberFilter(page, size, sort, status, personId, dateFrom, dateTo));
  }

  @PostMapping("/{id}/members")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(operationId = "addHouseholdMember", summary = "Add or transfer a member into a household")
  public HouseholdMemberResponse addMember(@PathVariable UUID id,
      @Valid @RequestBody HouseholdMemberAddRequest request) {
    return service.addMember(id, request);
  }

  @PostMapping("/{id}/members/{memberId}/end")
  @Operation(operationId = "endHouseholdMember", summary = "End a household membership period")
  public HouseholdMemberResponse endMember(@PathVariable UUID id, @PathVariable UUID memberId,
      @Valid @RequestBody HouseholdMemberEndRequest request) {
    return service.endMember(id, memberId, request.endDate);
  }

  @GetMapping("/{id}/head-history")
  @Operation(operationId = "listHouseholdHeadHistory", summary = "List household head history")
  public List<HouseholdHeadTermResponse> headHistory(@PathVariable UUID id) { return service.headHistory(id); }

  @PostMapping("/{id}/head/transfer")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(operationId = "transferHouseholdHead", summary = "Transfer household headship")
  public HouseholdHeadTermResponse transferHead(@PathVariable UUID id,
      @Valid @RequestBody HouseholdHeadTransferRequest request) {
    return service.transferHead(id, request);
  }

  @PostMapping("/{id}/close")
  @Operation(operationId = "closeHousehold", summary = "Close a household")
  public HouseholdDetailResponse close(@PathVariable UUID id, @Valid @RequestBody HouseholdCloseRequest request) {
    return service.close(id, request);
  }
}
