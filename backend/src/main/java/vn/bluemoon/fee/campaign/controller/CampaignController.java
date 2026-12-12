package vn.bluemoon.fee.campaign.controller;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.fee.campaign.dto.CampaignListResponse;
import vn.bluemoon.fee.campaign.dto.CampaignRequest;
import vn.bluemoon.fee.campaign.dto.CampaignResponse;
import vn.bluemoon.fee.campaign.service.CampaignService;

@RestController
@RequestMapping("/api/v1/contribution-campaigns")
@Tag(name = "Contribution Campaigns")
public class CampaignController {
  private final CampaignService service;

  public CampaignController(CampaignService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(operationId = "listContributionCampaigns", summary = "List contribution campaigns")
  public ResponseEntity<CampaignListResponse> list(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(service.list(q, status, dateFrom, dateTo, pageable));
  }

  @PostMapping
  @Operation(operationId = "createContributionCampaign", summary = "Create a draft contribution campaign")
  public ResponseEntity<CampaignResponse> create(@Valid @RequestBody CampaignRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @GetMapping("/{id}")
  @Operation(operationId = "getContributionCampaign", summary = "Get one contribution campaign")
  public ResponseEntity<CampaignResponse> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
  }

  @PutMapping("/{id}")
  @Operation(operationId = "updateContributionCampaign", summary = "Replace a draft contribution campaign")
  public ResponseEntity<CampaignResponse> update(@PathVariable UUID id,
      @Valid @RequestBody CampaignRequest request) {
    return ResponseEntity.ok(service.update(id, request));
  }

  @PostMapping("/{id}/activate")
  @Operation(operationId = "activateContributionCampaign", summary = "Activate a draft contribution campaign")
  public ResponseEntity<CampaignResponse> activate(@PathVariable UUID id) {
    return ResponseEntity.ok(service.activate(id));
  }

  @PostMapping("/{id}/close")
  @Operation(operationId = "closeContributionCampaign", summary = "Close an active contribution campaign")
  public ResponseEntity<CampaignResponse> close(@PathVariable UUID id) {
    return ResponseEntity.ok(service.close(id));
  }

  @PostMapping("/{id}/cancel")
  @Operation(operationId = "cancelContributionCampaign", summary = "Cancel a draft or active contribution campaign")
  public ResponseEntity<CampaignResponse> cancel(@PathVariable UUID id) {
    return ResponseEntity.ok(service.cancel(id));
  }
}
