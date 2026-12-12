package vn.bluemoon.fee.billing.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.common.exception.ApiError;
import vn.bluemoon.fee.billing.BillingPreviewWarningCode;
import vn.bluemoon.fee.billing.dto.BillingCycleConfirmRequest;
import vn.bluemoon.fee.billing.dto.BillingCycleListResponse;
import vn.bluemoon.fee.billing.dto.BillingCyclePreviewResponse;
import vn.bluemoon.fee.billing.dto.BillingCycleResponse;
import vn.bluemoon.fee.billing.dto.BillingFeeTotal;
import vn.bluemoon.fee.billing.dto.BillingPreviewApartment;
import vn.bluemoon.fee.billing.dto.BillingPreviewChargeLine;
import vn.bluemoon.fee.billing.dto.BillingPreviewWarning;
import vn.bluemoon.fee.billing.dto.BillingRateSnapshot;
import vn.bluemoon.fee.billing.reference.ApartmentBillingReferenceService;
import vn.bluemoon.fee.billing.reference.BillingSubject;
import vn.bluemoon.fee.billing.repository.BillingCycleRepository;
import vn.bluemoon.fee.billing.repository.MandatoryChargeRepository;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.FeeCode;

@Service
public class BillingCycleService {
  static final int MIN_PAGE_SIZE = 1;
  static final int MAX_PAGE_SIZE = 100;
  static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final Set<String> SORT_FIELDS = Set.of(
      "billingMonth", "dueDate", "confirmedAt");

  private final BillingCycleRepository cycles;
  private final MandatoryChargeRepository charges;
  private final ApartmentBillingReferenceService apartments;
  private final Clock clock;

  @Autowired
  public BillingCycleService(BillingCycleRepository cycles, MandatoryChargeRepository charges,
      ApartmentBillingReferenceService apartments) {
    this(cycles, charges, apartments, Clock.systemUTC());
  }

  BillingCycleService(BillingCycleRepository cycles, MandatoryChargeRepository charges,
      ApartmentBillingReferenceService apartments, Clock clock) {
    this.cycles = cycles;
    this.charges = charges;
    this.apartments = apartments;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public BillingCyclePreviewResponse preview(LocalDate month) {
    requireMonth("month", month);
    Map<FeeCode, BillingRateSnapshot> rates = requireRates(month);
    long serviceTotal = 0;
    long managementTotal = 0;
    long apartmentCount = 0;
    List<BillingPreviewApartment> apartmentLines = new ArrayList<>();
    List<BillingPreviewWarning> warnings = new ArrayList<>();

    for (BillingSubject subject : apartments.nonRetiredOn(month)) {
      if (subject.ownerless()) {
        warnings.add(new BillingPreviewWarning(
            BillingPreviewWarningCode.APARTMENT_WITHOUT_OWNER,
            subject.apartmentId(), subject.code()));
        continue;
      }
      List<BillingPreviewChargeLine> lines = new ArrayList<>();
      long total = 0;
      for (FeeCode code : FeeCode.values()) {
        BillingRateSnapshot rate = rates.get(code);
        long amount = amountDue(subject.areaSquareMeters(), rate.rateVndPerSquareMeter());
        lines.add(new BillingPreviewChargeLine(
            code, rate.feeRateId(), rate.rateVndPerSquareMeter(), amount));
        total += amount;
        if (code == FeeCode.SERVICE_FEE) serviceTotal += amount;
        else managementTotal += amount;
      }
      apartmentCount++;
      apartmentLines.add(new BillingPreviewApartment(
          subject.apartmentId(), subject.code(), subject.ownerPersonId(),
          subject.areaSquareMeters(), lines, total));
    }

    return new BillingCyclePreviewResponse(
        month,
        List.of(rates.get(FeeCode.SERVICE_FEE), rates.get(FeeCode.MANAGEMENT_FEE)),
        List.of(
            new BillingFeeTotal(FeeCode.SERVICE_FEE, apartmentCount, serviceTotal),
            new BillingFeeTotal(FeeCode.MANAGEMENT_FEE, apartmentCount, managementTotal)),
        apartmentLines,
        warnings);
  }

  @Transactional
  public Confirmation confirm(BillingCycleConfirmRequest request) {
    LocalDate month = request.getMonth();
    LocalDate dueDate = request.getDueDate();
    requireMonth("month", month);
    if (dueDate == null) {
      throw FeeException.validation("dueDate", "A due date is required.");
    }
    if (dueDate.isBefore(month)) {
      throw FeeException.validation("dueDate", "dueDate must be on or after the billing month.");
    }

    Optional<BillingCycleResponse> existing = cycles.findByMonth(month);
    if (existing.isPresent()) return new Confirmation(existing.get(), false);

    Map<FeeCode, BillingRateSnapshot> rates = requireRates(month);
    List<BillingSubject> subjects = apartments.nonRetiredOn(month);
    List<BillingSubject> ownerless = subjects.stream().filter(BillingSubject::ownerless).toList();
    if (!ownerless.isEmpty()) {
      List<ApiError.Detail> details = ownerless.stream()
          .map(subject -> new ApiError.Detail("apartmentCode", "APARTMENT_WITHOUT_OWNER",
              subject.code()))
          .toList();
      throw FeeException.conflict("APARTMENT_WITHOUT_OWNER",
          "Non-retired apartments without an owner on the first calendar day cannot be billed.",
          details);
    }

    Optional<UUID> created = cycles.insertIfAbsent(month, dueDate);
    if (created.isEmpty()) {
      BillingCycleResponse concurrent = cycles.findByMonth(month)
          .orElseThrow(() -> FeeException.notFound("No billing cycle exists for this month."));
      return new Confirmation(concurrent, false);
    }

    for (BillingSubject subject : subjects) {
      for (FeeCode code : FeeCode.values()) {
        BillingRateSnapshot rate = rates.get(code);
        charges.insert(created.get(), subject.apartmentId(), subject.ownerPersonId(),
            rate.feeRateId(), code, subject.areaSquareMeters(), rate.rateVndPerSquareMeter(),
            amountDue(subject.areaSquareMeters(), rate.rateVndPerSquareMeter()), null);
      }
    }
    return new Confirmation(cycles.findById(created.get())
        .orElseThrow(() -> FeeException.notFound("No billing cycle exists for this id.")), true);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public BillingCycleListResponse list(LocalDate monthFrom, LocalDate monthTo, Pageable pageable) {
    if (monthFrom != null) requireMonth("monthFrom", monthFrom);
    if (monthTo != null) requireMonth("monthTo", monthTo);
    if (monthFrom != null && monthTo != null && monthFrom.isAfter(monthTo)) {
      throw FeeException.validation("monthTo", "monthTo must be on or after monthFrom.");
    }
    Sort sort = safeSort(pageable);
    long total = cycles.count(monthFrom, monthTo);
    List<BillingCycleResponse> items = cycles.findAll(
        monthFrom, monthTo, sort, pageable.getPageSize(), pageable.getOffset());
    int totalPages = total == 0 ? 0
        : (int) ((total + pageable.getPageSize() - 1) / pageable.getPageSize());
    return new BillingCycleListResponse(
        items, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
  }

  @Transactional(readOnly = true)
  public BillingCycleResponse get(UUID id) {
    return cycles.findById(id)
        .orElseThrow(() -> FeeException.notFound("No billing cycle exists for this id."));
  }

  static long amountDue(BigDecimal areaSquareMeters, long rateVndPerSquareMeter) {
    return areaSquareMeters.multiply(BigDecimal.valueOf(rateVndPerSquareMeter))
        .setScale(0, RoundingMode.HALF_UP)
        .longValueExact();
  }

  private Map<FeeCode, BillingRateSnapshot> requireRates(LocalDate month) {
    Map<FeeCode, BillingRateSnapshot> rates = new EnumMap<>(FeeCode.class);
    List<ApiError.Detail> missing = new ArrayList<>();
    for (FeeCode code : FeeCode.values()) {
      Optional<BillingRateSnapshot> rate = cycles.effectiveRate(code, month);
      if (rate.isPresent()) {
        rates.put(code, rate.get());
      } else {
        missing.add(new ApiError.Detail("feeCode", "FEE_RATE_MISSING",
            "No effective rate exists for " + code + " in this billing month."));
      }
    }
    if (!missing.isEmpty()) {
      throw FeeException.conflict("FEE_RATE_MISSING",
          "Both fixed fee types require an effective rate before billing.", missing);
    }
    return rates;
  }

  private void requireMonth(String field, LocalDate value) {
    if (value == null) {
      throw FeeException.validation(field, "A month boundary is required.");
    }
    if (value.getDayOfMonth() != 1) {
      throw FeeException.validation(field, "The date must be the first day of a month.");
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

  public record Confirmation(BillingCycleResponse cycle, boolean created) {}
}
