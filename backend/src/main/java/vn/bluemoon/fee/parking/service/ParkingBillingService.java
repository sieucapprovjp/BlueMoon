package vn.bluemoon.fee.parking.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.dto.ParkingChargeBatchResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeConfirmRequest;
import vn.bluemoon.fee.parking.dto.ParkingChargePreviewResponse;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.Cycle;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.BillableRegistration;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository.RateSnapshot;

/** FR-V2-007: monthly parking preview and idempotent confirmation (ADR-016, ADR-020). */
@Service
public class ParkingBillingService {
  private static final Logger LOG = LoggerFactory.getLogger(ParkingBillingService.class);

  private final ParkingReferenceRepository reference;
  private final VehicleFeeRateRepository rates;
  private final ParkingChargeRepository charges;

  public ParkingBillingService(ParkingReferenceRepository reference, VehicleFeeRateRepository rates,
      ParkingChargeRepository charges) {
    this.reference = reference;
    this.rates = rates;
    this.charges = charges;
  }

  public record Confirmation(ParkingChargeBatchResponse batch, boolean created) {}

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ParkingChargePreviewResponse preview(LocalDate month) {
    FeeListRules.requireMonth("month", month);
    List<BillableRegistration> billable = reference.billableOn(month);
    List<BillableRegistration> resolved = new ArrayList<>();
    List<ParkingChargePreviewResponse.Warning> warnings = new ArrayList<>();
    for (BillableRegistration row : billable) {
      if (row.withoutOccupancy()) {
        warnings.add(warning(ParkingChargePreviewResponse.WarningCode.HOUSEHOLD_WITHOUT_OCCUPANCY, row));
      } else if (row.ownerless()) {
        warnings.add(warning(ParkingChargePreviewResponse.WarningCode.APARTMENT_WITHOUT_OWNER, row));
      } else {
        resolved.add(row);
      }
    }
    Map<ParkingFeeCode, RateSnapshot> selected = requireRates(resolved, month);
    List<ParkingChargePreviewResponse.Line> lines = new ArrayList<>();
    Map<ParkingFeeCode, long[]> totals = new EnumMap<>(ParkingFeeCode.class);
    for (BillableRegistration row : resolved) {
      RateSnapshot rate = selected.get(row.vehicleType().feeCode());
      lines.add(new ParkingChargePreviewResponse.Line(row.registrationId(), row.plateNumber(),
          row.vehicleType(), row.householdId(), row.apartmentId(), row.apartmentCode(),
          row.ownerPersonId(), rate.feeCode(), rate.rateId(), rate.rateVndPerVehicle(),
          rate.rateVndPerVehicle()));
      long[] total = totals.computeIfAbsent(rate.feeCode(), code -> new long[2]);
      total[0]++;
      total[1] += rate.rateVndPerVehicle();
    }
    List<ParkingChargePreviewResponse.Total> totalLines = new ArrayList<>();
    totals.forEach((code, total) ->
        totalLines.add(new ParkingChargePreviewResponse.Total(code, total[0], total[1])));
    List<ParkingChargePreviewResponse.Rate> rateLines = selected.values().stream()
        .map(rate -> new ParkingChargePreviewResponse.Rate(rate.feeCode(), rate.rateId(),
            rate.rateVndPerVehicle())).toList();
    return new ParkingChargePreviewResponse(month, rateLines, totalLines, lines, warnings);
  }

  @Transactional
  public Confirmation confirm(ParkingChargeConfirmRequest request) {
    UUID actor = FeeListRules.requireActor();
    LocalDate month = request.getMonth();
    FeeListRules.requireMonth("month", month);
    Cycle cycle = charges.findCycleByMonth(month).orElseThrow(() -> FeeException.conflict(
        "BILLING_CYCLE_NOT_CONFIRMED",
        "Confirm the mandatory billing cycle of this month before its parking charges."));
    charges.lockCycle(cycle.id());
    if (charges.existsForCycle(cycle.id())) {
      return new Confirmation(charges.summary(cycle), false);
    }

    List<BillableRegistration> billable = reference.billableOn(month);
    List<ApiError.Detail> unresolved = new ArrayList<>();
    String code = null;
    for (BillableRegistration row : billable) {
      if (row.withoutOccupancy() || row.ownerless()) {
        String reason = row.withoutOccupancy() ? "HOUSEHOLD_WITHOUT_OCCUPANCY" : "APARTMENT_WITHOUT_OWNER";
        if (code == null) code = reason;
        unresolved.add(new ApiError.Detail("plateNumber", reason, row.plateNumber()));
      }
    }
    if (!unresolved.isEmpty()) {
      throw FeeException.conflict(code,
          "Registrations without an occupied apartment or an owner on the first day cannot be billed.",
          unresolved);
    }
    Map<ParkingFeeCode, RateSnapshot> selected = requireRates(billable, month);
    int created = 0;
    for (BillableRegistration row : billable) {
      try {
        charges.insert(cycle.id(), row, selected.get(row.vehicleType().feeCode()), null, actor);
        created++;
      } catch (DataIntegrityViolationException ex) {
        // The unique active charge guard fired, so another transaction already billed it.
        throw FeeException.conflict("PARKING_CHARGE_DUPLICATE",
            "A parking charge already exists for registration " + row.plateNumber() + ".");
      }
    }
    LOG.info("Parking charges for {} confirmed: {} created.", month, created);
    return new Confirmation(charges.summary(cycle), created > 0);
  }

  /** A rate is required only for fee codes that have at least one billable registration. */
  private Map<ParkingFeeCode, RateSnapshot> requireRates(List<BillableRegistration> rows, LocalDate month) {
    Map<ParkingFeeCode, RateSnapshot> selected = new EnumMap<>(ParkingFeeCode.class);
    List<ApiError.Detail> missing = new ArrayList<>();
    for (BillableRegistration row : rows) {
      ParkingFeeCode feeCode = row.vehicleType().feeCode();
      if (selected.containsKey(feeCode) || missing.stream().anyMatch(d -> d.message().contains(feeCode.name()))) {
        continue;
      }
      Optional<RateSnapshot> rate = rates.effectiveRate(feeCode, month);
      if (rate.isPresent()) {
        selected.put(feeCode, rate.get());
      } else {
        missing.add(new ApiError.Detail("feeCode", "PARKING_RATE_MISSING",
            "No effective rate exists for " + feeCode.name() + " in this month."));
      }
    }
    if (!missing.isEmpty()) {
      throw FeeException.conflict("PARKING_RATE_MISSING",
          "A parking rate is required for every vehicle type that has a billable registration.", missing);
    }
    return selected;
  }

  private static ParkingChargePreviewResponse.Warning warning(
      ParkingChargePreviewResponse.WarningCode code, BillableRegistration row) {
    return new ParkingChargePreviewResponse.Warning(code, row.registrationId(), row.plateNumber(),
        row.apartmentCode());
  }
}
