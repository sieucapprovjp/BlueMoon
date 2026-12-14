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
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.parking.dto.ParkingChargeListResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeResponse;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.Cycle;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.Filter;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.LockedParkingCharge;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.BillableRegistration;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository.RateSnapshot;

/** Listing, void and atomic replacement of parking charges (FR-V2-007, ADR-016). */
@Service
public class ParkingChargeService {
  private static final String CONFLICT = "PARKING_CHARGE_STATE_CONFLICT";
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

  /** A replacement outcome; {@code created} is false when an earlier request already replaced the charge. */
  public record Replacement(ParkingChargeResponse charge, boolean created) {}

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ParkingChargeListResponse list(LocalDate billingMonth, String status, UUID apartmentId,
      UUID householdId, Pageable pageable) {
    FeeListRules.optionalMonth("billingMonth", billingMonth);
    Filter filter = new Filter(billingMonth,
        FeeListRules.parseOptional(MandatoryChargeLifecycleStatus.class, "status", status),
        apartmentId, householdId);
    Sort sort = FeeListRules.safeSort(pageable, SORT_FIELDS, Sort.by(Sort.Order.desc("billingMonth")));
    LocalDate today = FeeListRules.businessDate(clock);
    long total = charges.count(filter);
    List<ParkingChargeResponse> items = charges.findAll(filter, today, sort, pageable.getPageSize(),
        pageable.getOffset());
    return new ParkingChargeListResponse(items, pageable.getPageNumber(), pageable.getPageSize(), total,
        FeeListRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional
  public ParkingChargeResponse voidCharge(UUID id, String rawReason) {
    UUID actor = FeeListRules.requireActor();
    String reason = requireReason(rawReason);
    LockedParkingCharge charge = charges.lockCharge(id).orElseThrow(this::notFound);
    if (charge.status() != MandatoryChargeLifecycleStatus.ACTIVE) {
      throw FeeException.conflict(CONFLICT, "The charge is already void.");
    }
    if (charges.hasEffectiveAllocation(id)) {
      throw FeeException.conflict(CONFLICT, "A charge with an effective receipt allocation cannot be voided.");
    }
    charges.voidCharge(id, reason, actor);
    return get(id);
  }

  /**
   * Voids an active, unallocated charge and creates its linked replacement in one transaction, or
   * follows a voided charge that has no replacement. Repeating it returns the existing replacement.
   */
  @Transactional
  public Replacement replace(UUID id, String rawReason) {
    UUID actor = FeeListRules.requireActor();
    String reason = requireReason(rawReason);
    LockedParkingCharge charge = charges.lockCharge(id).orElseThrow(this::notFound);
    Optional<UUID> existing = charges.findReplacementId(id);
    if (existing.isPresent()) {
      return new Replacement(get(existing.get()), false);
    }
    if (charge.status() == MandatoryChargeLifecycleStatus.ACTIVE) {
      if (charges.hasEffectiveAllocation(id)) {
        throw FeeException.conflict(CONFLICT,
            "A charge with an effective receipt allocation cannot be replaced.");
      }
      charges.voidCharge(id, reason, actor);
    }
    Cycle cycle = charges.findCycleById(charge.billingCycleId()).orElseThrow(this::notFound);
    BillableRegistration subject = reference
        .billableRegistration(charge.vehicleRegistrationId(), charge.billingMonth())
        .orElseThrow(() -> FeeException.conflict(CONFLICT,
            "The registration no longer covers the first day of the billing month."));
    if (subject.ownerless()) {
      throw FeeException.conflict(CONFLICT,
          "The apartment had no owner on the first day of the billing month.");
    }
    RateSnapshot rate = rates.effectiveRate(charge.feeCode(), charge.billingMonth())
        .orElseThrow(() -> FeeException.conflict(CONFLICT,
            "No effective rate exists for " + charge.feeCode() + " in the billing month."));
    UUID replacement;
    try {
      replacement = charges.insert(cycle, subject, rate, charge.id(), actor);
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict(CONFLICT, "The charge already has a replacement.");
    }
    return new Replacement(get(replacement), true);
  }

  private ParkingChargeResponse get(UUID id) {
    return charges.findById(id, FeeListRules.businessDate(clock)).orElseThrow(this::notFound);
  }

  private static String requireReason(String raw) {
    String reason = raw == null ? "" : raw.trim();
    if (reason.isEmpty()) throw FeeException.validation("reason", "A reason is required.");
    return reason;
  }

  private FeeException notFound() {
    return FeeException.notFound("No parking charge exists for this id.");
  }
}
