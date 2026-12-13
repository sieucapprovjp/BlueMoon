package vn.bluemoon.fee.statistics.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.fee.statistics.dto.ContributionStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsResponse;
import vn.bluemoon.fee.statistics.service.FeeStatisticsService;

@RestController
@RequestMapping("/api/v1/statistics")
@Tag(name = "Statistics")
public class FeeStatisticsController {
  private final FeeStatisticsService service;

  public FeeStatisticsController(FeeStatisticsService service) {
    this.service = service;
  }

  @GetMapping("/mandatory-fees")
  @Operation(operationId = "getMandatoryFeeStatistics", summary = "Mandatory-fee collection statistics")
  public ResponseEntity<MandatoryFeeStatisticsResponse> mandatoryFees(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthTo,
      @RequestParam(required = false) String feeCode) {
    return ResponseEntity.ok(service.mandatoryFees(monthFrom, monthTo, feeCode));
  }

  @GetMapping("/contributions")
  @Operation(operationId = "getContributionStatistics", summary = "Voluntary-contribution statistics")
  public ResponseEntity<ContributionStatisticsResponse> contributions(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidTo,
      @RequestParam(required = false) UUID campaignId) {
    return ResponseEntity.ok(service.contributions(paidFrom, paidTo, campaignId));
  }
}
