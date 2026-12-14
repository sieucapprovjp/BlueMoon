package vn.bluemoon.fee.utility.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.dto.ChargeVoidRequest;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.utility.dto.UtilityNoticeCreateRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeListResponse;
import vn.bluemoon.fee.utility.dto.UtilityNoticeResponse;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.ApartmentSubject;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.Filter;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.LockedNotice;

/** FR-V2-004/008: provider notices that post one owner-liable charge immediately (ADR-017, ADR-020). */
@Service
public class UtilityNoticeService {
  private static final Logger LOG = LoggerFactory.getLogger(UtilityNoticeService.class);
  private static final Set<String> SORT_FIELDS = Set.of(
      "serviceMonth", "apartmentCode", "utilityType", "amountVnd", "createdAt");
  private static final int READING_SCALE = 3;
  private static final int READING_INTEGER_DIGITS = 11;

  private final UtilityNoticeRepository notices;
  private final Clock clock;

  @Autowired
  public UtilityNoticeService(UtilityNoticeRepository notices) {
    this(notices, Clock.systemUTC());
  }

  UtilityNoticeService(UtilityNoticeRepository notices, Clock clock) {
    this.notices = notices;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public UtilityNoticeListResponse list(LocalDate serviceMonth, String utilityType, String status,
      UUID apartmentId, String provider, Pageable pageable) {
    FeeListRules.optionalMonth("serviceMonth", serviceMonth);
    Filter filter = new Filter(serviceMonth,
        FeeListRules.parseOptional(UtilityType.class, "utilityType", utilityType),
        FeeListRules.parseOptional(MandatoryChargeLifecycleStatus.class, "status", status),
        apartmentId, provider == null || provider.isBlank() ? null : provider.trim());
    Sort sort = FeeListRules.safeSort(pageable, SORT_FIELDS, Sort.by(Sort.Order.desc("serviceMonth")));
    long total = notices.count(filter);
    List<UtilityNoticeResponse> items = notices.findAll(filter, sort, pageable.getPageSize(),
        pageable.getOffset());
    return new UtilityNoticeListResponse(items, pageable.getPageNumber(), pageable.getPageSize(), total,
        FeeListRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional(readOnly = true)
  public UtilityNoticeResponse get(UUID id) {
    return notices.findById(id).orElseThrow(this::notFound);
  }

  @Transactional
  public UtilityNoticeResponse create(UtilityNoticeCreateRequest request) {
    UUID actor = FeeListRules.requireActor();
    UtilityType type = FeeListRules.parseRequired(UtilityType.class, "utilityType", request.getUtilityType());
    LocalDate month = request.getServiceMonth();
    FeeListRules.requireMonth("serviceMonth", month);
    String provider = FeeListRules.requiredText("provider", request.getProvider());
    String reference = FeeListRules.optionalText("providerReference", request.getProviderReference());
    long amount = request.getAmountVnd();
    if (amount <= 0) throw FeeException.validation("amountVnd", "The amount must be positive.");
    if (request.getDueDate().isBefore(month)) {
      throw FeeException.validation("dueDate", "dueDate must be on or after the service month.");
    }
    validateReadings(type, request.getReadingFrom(), request.getReadingTo());

    LocalDate today = FeeListRules.businessDate(clock);
    ApartmentSubject apartment = notices.apartmentOn(request.getApartmentId(), today)
        .orElseThrow(() -> FeeException.validation("apartmentId", "No apartment exists for this id."));
    if (apartment.retired()) {
      throw FeeException.validation("apartmentId", "The apartment is retired.");
    }
    if (apartment.ownerPersonId() == null) {
      throw FeeException.conflict("APARTMENT_WITHOUT_OWNER", "apartmentId",
          "The apartment has no owner on the posting date.");
    }
    if (request.getReplacesNoticeId() != null) {
      requireReplaceable(request, type, month, provider);
    }
    if (notices.activeDuplicateExists(apartment.id(), type, month, provider)) {
      throw duplicate();
    }

    UUID noticeId;
    UUID chargeId;
    try {
      noticeId = notices.insertNotice(apartment.id(), type, month, provider, reference, amount,
          request.getDueDate(), scaled(request.getReadingFrom()), scaled(request.getReadingTo()),
          request.getReplacesNoticeId(), actor);
      chargeId = notices.insertCharge(noticeId, apartment.id(), apartment.ownerPersonId(), amount, actor);
    } catch (DataIntegrityViolationException ex) {
      String detail = String.valueOf(ex.getMostSpecificCause().getMessage());
      if (detail.contains("uq_utility_notice_replacement")) {
        throw FeeException.conflict("NOTICE_ALREADY_REPLACED", "replacesNoticeId",
            "The voided notice already has a replacement.");
      }
      throw duplicate();
    }
    LOG.info("Utility notice {} posted charge {} for apartment {} ({} {}).", noticeId, chargeId,
        apartment.code(), type, month);
    return get(noticeId);
  }

  @Transactional
  public UtilityNoticeResponse voidNotice(UUID id, ChargeVoidRequest request) {
    UUID actor = FeeListRules.requireActor();
    String reason = request.getReason() == null ? null : request.getReason().trim();
    if (reason == null || reason.isEmpty()) {
      throw FeeException.validation("reason", "A void reason is required.");
    }
    LockedNotice notice = notices.lockNotice(id).orElseThrow(this::notFound);
    if (notice.status() != MandatoryChargeLifecycleStatus.ACTIVE) {
      throw FeeException.conflict("CHARGE_ALREADY_VOID", "The notice is already void.");
    }
    if (notices.hasEffectiveAllocation(notice.chargeId())) {
      throw FeeException.conflict("CHARGE_HAS_EFFECTIVE_ALLOCATION",
          "A charge with an effective receipt allocation cannot be voided.");
    }
    notices.voidNoticeAndCharge(id, notice.chargeId(), reason, actor);
    return get(id);
  }

  private void requireReplaceable(UtilityNoticeCreateRequest request, UtilityType type,
      LocalDate month, String provider) {
    LockedNotice original = notices.lockNotice(request.getReplacesNoticeId()).orElseThrow(
        () -> FeeException.validation("replacesNoticeId", "No utility notice exists for this id."));
    if (original.status() != MandatoryChargeLifecycleStatus.VOID) {
      throw FeeException.conflict("NOTICE_NOT_VOID", "replacesNoticeId", "Only a voided notice can be replaced.");
    }
    if (notices.hasReplacement(original.id())) {
      throw FeeException.conflict("NOTICE_ALREADY_REPLACED", "replacesNoticeId",
          "The voided notice already has a replacement.");
    }
    if (!original.apartmentId().equals(request.getApartmentId()) || original.utilityType() != type
        || !original.serviceMonth().equals(month) || !original.provider().equalsIgnoreCase(provider)) {
      throw FeeException.validation("replacesNoticeId",
          "A replacement must keep the apartment, utility type, service month, and provider.");
    }
  }

  private void validateReadings(UtilityType type, BigDecimal from, BigDecimal to) {
    if (from == null && to == null) return;
    if (!type.metered()) {
      throw FeeException.validation("readingFrom", type + " has no meter readings.");
    }
    if (from == null || to == null) {
      throw FeeException.validation("readingTo", "Supply both readings or neither.");
    }
    for (BigDecimal reading : List.of(from, to)) {
      if (reading.signum() < 0) {
        throw FeeException.validation("readingFrom", "A reading must not be negative.");
      }
      if (reading.stripTrailingZeros().scale() > READING_SCALE
          || reading.precision() - reading.scale() > READING_INTEGER_DIGITS) {
        throw FeeException.validation("readingFrom",
            "A reading allows at most 11 integer digits and 3 decimals.");
      }
    }
    if (to.compareTo(from) < 0) {
      throw FeeException.validation("readingTo", "readingTo must not be below readingFrom.");
    }
  }

  private static BigDecimal scaled(BigDecimal reading) {
    return reading == null ? null : reading.setScale(READING_SCALE);
  }

  private FeeException duplicate() {
    return FeeException.conflict("UTILITY_NOTICE_DUPLICATE",
        "An active notice already exists for this apartment, utility type, service month and provider.");
  }

  private FeeException notFound() {
    return FeeException.notFound("No utility notice exists for this id.");
  }
}
