package vn.bluemoon.fee.parking.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.fee.billing.BillingPreviewWarningCode;
import vn.bluemoon.fee.billing.dto.BillingPreviewWarning;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.dto.ParkingChargeConfirmResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargePreviewResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeResponse;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.Cycle;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.BillableRegistration;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository.RateSnapshot;

/** FR-V2-007: monthly parking preview and idempotent confirmation (ADR-016, ADR-017). */
@Service
public class ParkingBillingService {
  private static final Logger LOG = LoggerFactory.getLogger(ParkingBillingService.class);

  private final ParkingReferenceRepository reference;
  private final VehicleFeeRateRepository rates;
  private final ParkingChargeRepository charges;
  private final Clock clock;

  @Autowired
  public ParkingBillingService(ParkingReferenceRepository reference, VehicleFeeRateRepository rates,
      ParkingChargeRepository charges) {
    this(reference, rates, charges, Clock.systemUTC());
  }

  ParkingBillingService(ParkingReferenceRepository reference, VehicleFeeRateRepository rates,
      ParkingChargeRepository charges, Clock clock) {
    this.reference = reference;
    this.rates = rates;
    this.charges = charges;
    this.clock = clock;
  }

  /** The outcome of a confirmation; {@code created} is false when the month was already confirmed. */
  public record Confirmation(ParkingChargeConfirmResponse body, boolean created) {}

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ParkingChargePreviewResponse preview(LocalDate billingMonth) {
    FeeListRules.requireMonth("billingMonth", billingMonth);
    List<BillableRegistration> billable = reference.billableOn(billingMonth);
    Map<ParkingFeeCode, RateSnapshot> selected = requireRates(billable, billingMonth);
    List<ParkingChargePreviewResponse.Row> rows = new ArrayList<>();
    long total = 0;
    for (BillableRegistration row : billable) {
      RateSnapshot rate = selected.get(row.vehicleType().feeCode());
      rows.add(new ParkingChargePreviewResponse.Row(row.apartmentId(), row.apartmentCode(),
          row.ownerPersonId(), row.vehicleId(), row.registrationId(), row.plateNumber(),
          row.vehicleType(), rate.feeCode(), rate.rateVndPerVehicle(), rate.rateVndPerVehicle()));
      total += rate.rateVndPerVehicle();
    }
    return new ParkingChargePreviewResponse(billingMonth, rows, rows.size(), total, ownerWarnings(billable));
  }

  /** A preview still lists an ownerless apartment's vehicles; it only warns, and confirmation is what blocks. */
  private static List<BillingPreviewWarning> ownerWarnings(List<BillableRegistration> billable) {
    Map<UUID, BillingPreviewWarning> byApartment = new LinkedHashMap<>();
    for (BillableRegistration row : billable) {
      if (row.ownerless()) {
        byApartment.putIfAbsent(row.apartmentId(), new BillingPreviewWarning(
            BillingPreviewWarningCode.APARTMENT_WITHOUT_OWNER, row.apartmentId(), row.apartmentCode()));
      }
    }
    return List.copyOf(byApartment.values());
  }

  @Transactional
  public Confirmation confirm(LocalDate billingMonth) {
    UUID actor = FeeListRules.requireActor();
    FeeListRules.requireMonth("billingMonth", billingMonth);
    Cycle found = charges.findCycleByMonth(billingMonth).orElseThrow(() -> FeeException.conflict(
        "BILLING_CYCLE_MISSING",
        "Confirm the mandatory billing cycle of this month before its parking charges."));
    charges.lockCycle(found.id());
    // Re-read under the lock so a concurrent confirmation that just finished is seen.
    Cycle cycle = charges.findCycleById(found.id()).orElseThrow();
    LocalDate today = FeeListRules.businessDate(clock);
    if (cycle.parkingConfirmed()) {
      return new Confirmation(body(cycle, today), false);
    }
    List<BillableRegistration> billable = reference.billableOn(billingMonth);
    requireOwners(billable);
    Map<ParkingFeeCode, RateSnapshot> selected = requireRates(billable, billingMonth);
    try {
      for (BillableRegistration row : billable) {
        charges.insert(cycle, row, selected.get(row.vehicleType().feeCode()), null, actor);
      }
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict("PARKING_CHARGE_STATE_CONFLICT",
          "A parking charge already exists for a registration of this month.");
    }
    charges.markParkingConfirmed(cycle.id(), actor);
    LOG.info("Parking charges for {} confirmed: {} created.", billingMonth, billable.size());
    return new Confirmation(body(cycle, today), true);
  }

  private ParkingChargeConfirmResponse body(Cycle cycle, LocalDate today) {
    List<ParkingChargeResponse> items = charges.findActiveByCycle(cycle.id(), today);
    long total = items.stream().mapToLong(ParkingChargeResponse::amountDue).sum();
    return new ParkingChargeConfirmResponse(cycle.billingMonth(), items.size(), total, items);
  }

  private void requireOwners(List<BillableRegistration> billable) {
    List<ApiError.Detail> ownerless = billable.stream().filter(BillableRegistration::ownerless)
        .map(row -> new ApiError.Detail("apartmentCode", "APARTMENT_WITHOUT_OWNER",
            row.apartmentCode() + " (" + row.plateNumber() + ")"))
        .toList();
    if (!ownerless.isEmpty()) {
      throw FeeException.conflict("APARTMENT_WITHOUT_OWNER",
          "An apartment with a billable vehicle had no owner on the first day of the month.", ownerless);
    }
  }

  /** A rate is required only for fee codes that have at least one billable registration. */
  private Map<ParkingFeeCode, RateSnapshot> requireRates(List<BillableRegistration> rows, LocalDate month) {
    Map<ParkingFeeCode, RateSnapshot> selected = new EnumMap<>(ParkingFeeCode.class);
    List<ApiError.Detail> missing = new ArrayList<>();
    List<ParkingFeeCode> checked = new ArrayList<>();
    for (BillableRegistration row : rows) {
      ParkingFeeCode feeCode = row.vehicleType().feeCode();
      if (checked.contains(feeCode)) continue;
      checked.add(feeCode);
      Optional<RateSnapshot> rate = rates.effectiveRate(feeCode, month);
      if (rate.isPresent()) {
        selected.put(feeCode, rate.get());
      } else {
        missing.add(new ApiError.Detail("feeCode", "VEHICLE_FEE_RATE_MISSING",
            "No effective rate exists for " + feeCode.name() + " in this month."));
      }
    }
    if (!missing.isEmpty()) {
      throw FeeException.conflict("VEHICLE_FEE_RATE_MISSING",
          "A parking rate is required for every vehicle type that has a billable registration.", missing);
    }
    return selected;
  }
}
