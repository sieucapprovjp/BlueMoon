package vn.bluemoon.fee.billing.service;

import static vn.bluemoon.fee.billing.service.BillingCycleService.BUILDING_ZONE;
import static vn.bluemoon.fee.billing.service.BillingCycleService.amountDue;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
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
import vn.bluemoon.fee.billing.dto.BillingRateSnapshot;
import vn.bluemoon.fee.billing.dto.ChargeVoidRequest;
import vn.bluemoon.fee.billing.dto.MandatoryChargeListResponse;
import vn.bluemoon.fee.billing.dto.MandatoryChargeResponse;
import vn.bluemoon.fee.billing.reference.ApartmentBillingReferenceService;
import vn.bluemoon.fee.billing.reference.BillingSubject;
import vn.bluemoon.fee.billing.repository.BillingCycleRepository;
import vn.bluemoon.fee.billing.repository.LockedCharge;
import vn.bluemoon.fee.billing.repository.MandatoryChargeRepository;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.FeeCode;

@Service
public class MandatoryChargeService {
  static final int MIN_PAGE_SIZE = 1;
  static final int MAX_PAGE_SIZE = 100;
  private static final Set<String> SORT_FIELDS = Set.of(
      "billingMonth", "apartmentCode", "feeCode", "amountDue");

  private final MandatoryChargeRepository repository;
  private final BillingCycleRepository cycles;
  private final ApartmentBillingReferenceService apartments;
  private final Clock clock;

  @Autowired
  public MandatoryChargeService(MandatoryChargeRepository repository,
      BillingCycleRepository cycles, ApartmentBillingReferenceService apartments) {
    this(repository, cycles, apartments, Clock.systemUTC());
  }

  MandatoryChargeService(MandatoryChargeRepository repository, BillingCycleRepository cycles,
      ApartmentBillingReferenceService apartments, Clock clock) {
    this.repository = repository;
    this.cycles = cycles;
    this.apartments = apartments;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public MandatoryChargeListResponse list(LocalDate billingMonth, String feeCode, String status,
      String paymentStatus, Pageable pageable) {
    FeeCode parsedFeeCode = parseFeeCode(feeCode);
    MandatoryChargeLifecycleStatus parsedStatus = parseStatus(status);
    MandatoryChargePaymentStatus parsedPaymentStatus = parsePaymentStatus(paymentStatus);
    if (billingMonth != null && billingMonth.getDayOfMonth() != 1) {
      throw FeeException.validation("billingMonth", "The date must be the first day of a month.");
    }
    Sort sort = safeSort(pageable);
    LocalDate today = businessDate();
    long total = repository.count(
        billingMonth, parsedFeeCode, parsedStatus, parsedPaymentStatus, today);
    List<MandatoryChargeResponse> items = repository.findAll(
        billingMonth, parsedFeeCode, parsedStatus, parsedPaymentStatus, today, sort,
        pageable.getPageSize(), pageable.getOffset());
    int totalPages = total == 0 ? 0
        : (int) ((total + pageable.getPageSize() - 1) / pageable.getPageSize());
    return new MandatoryChargeListResponse(
        items, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
  }

  @Transactional(readOnly = true)
  public MandatoryChargeResponse get(UUID id) {
    return repository.findById(id, businessDate())
        .orElseThrow(() -> FeeException.notFound("No mandatory charge exists for this id."));
  }

  @Transactional
  public MandatoryChargeResponse voidCharge(UUID id, ChargeVoidRequest request) {
    String reason = request.getReason() == null ? null : request.getReason().trim();
    if (reason == null || reason.isEmpty()) {
      throw FeeException.validation("reason", "A void reason is required.");
    }
    LockedCharge charge = lock(id);
    if (charge.status() != MandatoryChargeLifecycleStatus.ACTIVE) {
      throw FeeException.conflict("CHARGE_ALREADY_VOID", "The charge is already void.");
    }
    if (repository.hasEffectiveAllocation(id)) {
      throw FeeException.conflict("CHARGE_HAS_EFFECTIVE_ALLOCATION",
          "A charge with an effective receipt allocation cannot be voided.");
    }
    repository.voidCharge(id, reason);
    return get(id);
  }

  @Transactional
  public MandatoryChargeResponse createReplacement(UUID id) {
    LockedCharge charge = lock(id);
    if (charge.status() != MandatoryChargeLifecycleStatus.VOID) {
      throw FeeException.conflict("CHARGE_NOT_VOID", "Only a voided charge can be replaced.");
    }
    if (repository.hasReplacement(id)) {
      throw FeeException.conflict("CHARGE_ALREADY_REPLACED",
          "The voided charge already has a replacement.");
    }
    if (!apartments.lockApartment(charge.apartmentId())) {
      throw FeeException.conflict("APARTMENT_WITHOUT_OWNER",
          "The apartment is no longer available for billing.");
    }
    BillingSubject subject = apartments.subject(charge.apartmentId(), charge.billingMonth())
        .orElseThrow(() -> FeeException.conflict("APARTMENT_WITHOUT_OWNER",
            "The apartment is no longer available for billing."));
    if (subject.ownerless()) {
      throw FeeException.conflict("APARTMENT_WITHOUT_OWNER",
          "The apartment has no owner on the first calendar day of the billing month.",
          List.of(new ApiError.Detail(
              "apartmentCode", "APARTMENT_WITHOUT_OWNER", subject.code())));
    }
    BillingRateSnapshot rate = cycles.effectiveRate(charge.feeCode(), charge.billingMonth())
        .orElseThrow(() -> FeeException.conflict("FEE_RATE_MISSING",
            "No effective rate exists for this fee type in the billing month.",
            List.of(new ApiError.Detail("feeCode", "FEE_RATE_MISSING",
                "No effective rate exists for " + charge.feeCode() + "."))));

    UUID replacement;
    try {
      replacement = repository.insert(charge.billingCycleId(), subject.apartmentId(),
          subject.ownerPersonId(), rate.feeRateId(), charge.feeCode(),
          subject.areaSquareMeters(), rate.rateVndPerSquareMeter(),
          amountDue(subject.areaSquareMeters(), rate.rateVndPerSquareMeter()), charge.id());
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict("CHARGE_ALREADY_REPLACED",
          "The voided charge already has a replacement.");
    }
    return get(replacement);
  }

  private LockedCharge lock(UUID id) {
    return repository.findLockedById(id)
        .orElseThrow(() -> FeeException.notFound("No mandatory charge exists for this id."));
  }

  private FeeCode parseFeeCode(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return FeeCode.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("feeCode", "Unsupported fee code: " + raw);
    }
  }

  private MandatoryChargeLifecycleStatus parseStatus(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return MandatoryChargeLifecycleStatus.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("status", "Unsupported charge status: " + raw);
    }
  }

  private MandatoryChargePaymentStatus parsePaymentStatus(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return MandatoryChargePaymentStatus.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("paymentStatus", "Unsupported payment status: " + raw);
    }
  }

  private Sort safeSort(Pageable pageable) {
    int size = pageable.getPageSize();
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw FeeException.validation("size",
          "Page size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE + ".");
    }
    if (pageable.getSort().isUnsorted()) {
      return Sort.by(Sort.Order.desc("billingMonth"));
    }
    if (pageable.getSort().stream().count() > 1) {
      throw FeeException.validation("sort", "Only one sort field may be supplied.");
    }
    pageable.getSort().forEach(order -> {
      if (!SORT_FIELDS.contains(order.getProperty())) {
        throw FeeException.validation("sort", "Unsupported sort field: " + order.getProperty());
      }
    });
    return pageable.getSort();
  }

  private LocalDate businessDate() {
    return LocalDate.now(clock.withZone(BUILDING_ZONE));
  }
}
