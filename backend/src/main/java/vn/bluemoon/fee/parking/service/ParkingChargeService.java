package vn.bluemoon.fee.parking.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.billing.dto.ChargeVoidRequest;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.dto.ParkingChargeListResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeResponse;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.Filter;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.LockedParkingCharge;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.BillableRegistration;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository.RateSnapshot;

/** Listing, void and replacement of parking charges (FR-V2-007, ADR-020). */
@Service
public class ParkingChargeService {
  private static final Set<String> SORT_FIELDS = Set.of(
      "billingMonth", "plateNumber", "apartmentCode", "amountDue");

  private final ParkingChargeRepository charges;
  private final ParkingReferenceRepository reference;
  private final VehicleFeeRateRepository rates;
  private final Clock clock;

  @Autowired
  public ParkingChargeService(ParkingChargeRepository charges, ParkingReferenceRepository reference,
      VehicleFeeRateRepository rates) {
    this(charges, reference, rates, Clock.systemUTC());
  }

  ParkingChargeService(ParkingChargeRepository charges, ParkingReferenceRepository reference,
      VehicleFeeRateRepository rates, Clock clock) {
    this.charges = charges;
    this.reference = reference;
    this.rates = rates;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ParkingChargeListResponse list(LocalDate billingMonth, String feeCode, String status,
      String paymentStatus, UUID apartmentId, UUID householdId, Pageable pageable) {
    FeeListRules.optionalMonth("billingMonth", billingMonth);
    Filter filter = new Filter(billingMonth,
        FeeListRules.parseOptional(ParkingFeeCode.class, "feeCode", feeCode),
        FeeListRules.parseOptional(MandatoryChargeLifecycleStatus.class, "status", status),
        FeeListRules.parseOptional(MandatoryChargePaymentStatus.class, "paymentStatus", paymentStatus),
        apartmentId, householdId);
    Sort sort = FeeListRules.safeSort(pageable, SORT_FIELDS, Sort.by(Sort.Order.desc("billingMonth")));
    LocalDate today = FeeListRules.businessDate(clock);
    long total = charges.count(filter, today);
    List<ParkingChargeResponse> items = charges.findAll(filter, today, sort, pageable.getPageSize(),
        pageable.getOffset());
    return new ParkingChargeListResponse(items, pageable.getPageNumber(), pageable.getPageSize(), total,
        FeeListRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional(readOnly = true)
  public ParkingChargeResponse get(UUID id) {
    return charges.findById(id, FeeListRules.businessDate(clock)).orElseThrow(this::notFound);
  }

  @Transactional
  public ParkingChargeResponse voidCharge(UUID id, ChargeVoidRequest request) {
    UUID actor = FeeListRules.requireActor();
    String reason = request.getReason() == null ? null : request.getReason().trim();
    if (reason == null || reason.isEmpty()) {
      throw FeeException.validation("reason", "A void reason is required.");
    }
    LockedParkingCharge charge = charges.lockCharge(id).orElseThrow(this::notFound);
    if (charge.status() != MandatoryChargeLifecycleStatus.ACTIVE) {
      throw FeeException.conflict("CHARGE_ALREADY_VOID", "The charge is already void.");
    }
    if (charges.hasEffectiveAllocation(id)) {
      throw FeeException.conflict("CHARGE_HAS_EFFECTIVE_ALLOCATION",
          "A charge with an effective receipt allocation cannot be voided.");
    }
    charges.voidCharge(id, reason, actor);
    return get(id);
  }

  @Transactional
  public ParkingChargeResponse createReplacement(UUID id) {
    UUID actor = FeeListRules.requireActor();
    LockedParkingCharge charge = charges.lockCharge(id).orElseThrow(this::notFound);
    if (charge.status() != MandatoryChargeLifecycleStatus.VOID) {
      throw FeeException.conflict("CHARGE_NOT_VOID", "Only a voided charge can be replaced.");
    }
    if (charges.hasReplacement(id)) {
      throw FeeException.conflict("CHARGE_ALREADY_REPLACED", "The voided charge already has a replacement.");
    }
    BillableRegistration subject = reference
        .billableRegistration(charge.vehicleRegistrationId(), charge.billingMonth())
        .orElseThrow(() -> FeeException.conflict("VEHICLE_NOT_BILLABLE",
            "The registration no longer covers the first day of the billing month."));
    if (subject.withoutOccupancy()) {
      throw FeeException.conflict("HOUSEHOLD_WITHOUT_OCCUPANCY",
          "The household occupied no apartment on the first day of the billing month.",
          List.of(new ApiError.Detail("plateNumber", "HOUSEHOLD_WITHOUT_OCCUPANCY", subject.plateNumber())));
    }
    if (subject.ownerless()) {
      throw FeeException.conflict("APARTMENT_WITHOUT_OWNER",
          "The apartment had no owner on the first day of the billing month.",
          List.of(new ApiError.Detail("apartmentCode", "APARTMENT_WITHOUT_OWNER", subject.apartmentCode())));
    }
    Optional<RateSnapshot> rate = rates.effectiveRate(charge.feeCode(), charge.billingMonth());
    if (rate.isEmpty()) {
      throw FeeException.conflict("PARKING_RATE_MISSING",
          "No effective rate exists for " + charge.feeCode() + " in the billing month.",
          List.of(new ApiError.Detail("feeCode", "PARKING_RATE_MISSING", charge.feeCode().name())));
    }
    UUID replacement;
    try {
      replacement = charges.insert(charge.billingCycleId(), subject, rate.get(), charge.id(), actor);
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict("CHARGE_ALREADY_REPLACED", "The voided charge already has a replacement.");
    }
    return get(replacement);
  }

  private FeeException notFound() {
    return FeeException.notFound("No parking charge exists for this id.");
  }
}
