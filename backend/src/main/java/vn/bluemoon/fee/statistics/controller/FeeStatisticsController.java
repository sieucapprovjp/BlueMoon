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
import vn.bluemoon.fee.statistics.dto.ParkingFeeStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.UtilityChargeStatisticsResponse;
import vn.bluemoon.fee.statistics.service.FamilyStatisticsService;
import vn.bluemoon.fee.statistics.service.FeeStatisticsService;

@RestController
@RequestMapping("/api/v1/statistics")
@Tag(name = "Statistics")
public class FeeStatisticsController {
  private final FeeStatisticsService service;
  private final FamilyStatisticsService families;

  public FeeStatisticsController(FeeStatisticsService service, FamilyStatisticsService families) {
    this.service = service;
    this.families = families;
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

  @GetMapping("/parking-fees")
  @Operation(operationId = "getParkingFeeStatistics", summary = "Parking-fee collection statistics")
  public ResponseEntity<ParkingFeeStatisticsResponse> parkingFees(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthTo,
      @RequestParam(required = false) String feeCode) {
    return ResponseEntity.ok(families.parking(monthFrom, monthTo, feeCode));
  }

  @GetMapping("/utility-charges")
  @Operation(operationId = "getUtilityChargeStatistics", summary = "Utility-charge collection statistics")
  public ResponseEntity<UtilityChargeStatisticsResponse> utilityCharges(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthFrom,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate monthTo,
      @RequestParam(required = false) String utilityType) {
    return ResponseEntity.ok(families.utility(monthFrom, monthTo, utilityType));
  }
}
