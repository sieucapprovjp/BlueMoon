package vn.bluemoon.fee.utility.service;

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
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.utility.dto.UtilityNoticeCreateRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeListResponse;
import vn.bluemoon.fee.utility.dto.UtilityNoticeReplaceRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeResponse;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.ApartmentSubject;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.Filter;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.Key;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.LockedNotice;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.Payload;

/** FR-V2-004/008: provider notices that post one owner-liable charge immediately (ADR-017). */
@Service
public class UtilityNoticeService {
  private static final Logger LOG = LoggerFactory.getLogger(UtilityNoticeService.class);
  private static final String DUPLICATE = "UTILITY_NOTICE_DUPLICATE";
  private static final String CONFLICT = "UTILITY_NOTICE_STATE_CONFLICT";
  private static final Set<String> SORT_FIELDS = Set.of(
      "serviceMonth", "apartmentCode", "utilityType", "amount", "createdAt");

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

  /** A posting outcome; {@code created} is false when an identical earlier request is returned. */
  public record Posting(UtilityNoticeResponse notice, boolean created) {}

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public UtilityNoticeListResponse list(LocalDate serviceMonth, String utilityType, String status,
      UUID apartmentId, Pageable pageable) {
    FeeListRules.optionalMonth("serviceMonth", serviceMonth);
    Filter filter = new Filter(serviceMonth,
        FeeListRules.parseOptional(UtilityType.class, "utilityType", utilityType),
        FeeListRules.parseOptional(MandatoryChargeLifecycleStatus.class, "status", status),
        apartmentId);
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
  public Posting create(UtilityNoticeCreateRequest request) {
    UUID actor = FeeListRules.requireActor();
    Parsed parsed = parse(request);
    ApartmentSubject apartment = requirePostable(parsed.key().apartmentId());
    notices.lockKey(parsed.key());
    Optional<UUID> active = notices.findActiveId(parsed.key());
    if (active.isPresent()) {
      if (notices.payloadOf(active.get()).equals(parsed.payload())) {
        return new Posting(get(active.get()), false);
      }
      throw FeeException.conflict(DUPLICATE,
          "An active notice with a different payload exists; use the replacement operation.");
    }
    if (notices.anyExists(parsed.key())) {
      throw FeeException.conflict(DUPLICATE,
          "This notice key has voided history; use the replacement operation to correct it.");
    }
    UUID noticeId = post(parsed, apartment, null, null, actor);
    return new Posting(get(noticeId), true);
  }

  @Transactional
  public UtilityNoticeResponse voidNotice(UUID id, String rawReason) {
    UUID actor = FeeListRules.requireActor();
    String reason = requireReason(rawReason);
    LockedNotice notice = notices.lockNotice(id).orElseThrow(this::notFound);
    if (notice.status() != MandatoryChargeLifecycleStatus.ACTIVE) {
      throw FeeException.conflict(CONFLICT, "The notice is already void.");
    }
    if (notices.hasEffectiveAllocation(notice.chargeId())) {
      throw FeeException.conflict(CONFLICT, "A charge with an effective receipt allocation cannot be voided.");
    }
    notices.voidNoticeAndCharge(id, notice.chargeId(), reason, actor);
    return get(id);
  }

  /**
   * Voids an active predecessor with its charge and posts the corrected notice, or follows a voided
   * predecessor that has no replacement. An identical retry returns the existing replacement.
   */
  @Transactional
  public Posting replace(UUID id, UtilityNoticeReplaceRequest request) {
    UUID actor = FeeListRules.requireActor();
    Parsed parsed = parse(request);
    String reason = requireReason(request.getReason());
    LockedNotice predecessor = notices.lockNotice(id).orElseThrow(this::notFound);
    Key key = parsed.key();
    if (!predecessor.apartmentId().equals(key.apartmentId()) || predecessor.utilityType() != key.utilityType()
        || !predecessor.serviceMonth().equals(key.serviceMonth())
        || !predecessor.provider().equals(key.provider())) {
      throw FeeException.validation("provider",
          "A replacement must keep the apartment, utility type, service month, and provider.");
    }
    notices.lockKey(key);
    Optional<UUID> existing = notices.findReplacementId(id);
    if (existing.isPresent()) {
      if (notices.payloadOf(existing.get()).equals(parsed.payload())) {
        return new Posting(get(existing.get()), false);
      }
      throw FeeException.conflict(CONFLICT, "The notice already has a replacement with a different payload.");
    }
    if (predecessor.status() == MandatoryChargeLifecycleStatus.ACTIVE) {
      if (notices.hasEffectiveAllocation(predecessor.chargeId())) {
        throw FeeException.conflict(CONFLICT,
            "A charge with an effective receipt allocation cannot be replaced.");
      }
      notices.voidNoticeAndCharge(id, predecessor.chargeId(), reason, actor);
    }
    ApartmentSubject apartment = requirePostable(key.apartmentId());
    UUID noticeId = post(parsed, apartment, id, predecessor.chargeId(), actor);
    return new Posting(get(noticeId), true);
  }

  private UUID post(Parsed parsed, ApartmentSubject apartment, UUID replacesNoticeId, UUID replacesChargeId,
      UUID actor) {
    UUID noticeId;
    try {
      noticeId = notices.insertNotice(parsed.key(), parsed.payload(), replacesNoticeId, actor);
      notices.insertCharge(noticeId, parsed.key(), apartment.ownerPersonId(), parsed.payload().amount(),
          replacesChargeId, actor);
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict(replacesNoticeId == null ? DUPLICATE : CONFLICT,
          "A notice already exists for this business key.");
    }
    LOG.info("Utility notice {} posted for apartment {} ({} {}).", noticeId, apartment.code(),
        parsed.key().utilityType(), parsed.key().serviceMonth());
    return noticeId;
  }

  private ApartmentSubject requirePostable(UUID apartmentId) {
    ApartmentSubject apartment = notices.apartmentOn(apartmentId, FeeListRules.businessDate(clock))
        .orElseThrow(() -> FeeException.notFound("No apartment exists for this id."));
    if (apartment.retired()) {
      throw FeeException.validation("apartmentId", "The apartment is retired.");
    }
    if (apartment.ownerPersonId() == null) {
      throw FeeException.conflict("APARTMENT_WITHOUT_OWNER", "apartmentId",
          "The apartment has no owner on the posting date.");
    }
    return apartment;
  }

  private record Parsed(Key key, Payload payload) {}

  private Parsed parse(UtilityNoticeCreateRequest request) {
    UtilityType type = FeeListRules.parseRequired(UtilityType.class, "utilityType", request.getUtilityType());
    FeeListRules.requireMonth("serviceMonth", request.getServiceMonth());
    String provider = FeeListRules.requiredText("provider", request.getProvider());
    String reference = FeeListRules.optionalText("providerReference", request.getProviderReference());
    Long amount = request.getAmount();
    if (amount == null || amount <= 0) throw FeeException.validation("amount", "The amount must be positive.");
    validateReadings(type, request.getReadingFrom(), request.getReadingTo());
    return new Parsed(new Key(request.getApartmentId(), type, request.getServiceMonth(), provider),
        new Payload(reference, amount, request.getReadingFrom(), request.getReadingTo()));
  }

  private void validateReadings(UtilityType type, Long from, Long to) {
    if (!type.metered()) {
      if (from != null || to != null) {
        throw FeeException.validation("readingFrom", type + " has no meter readings.");
      }
      return;
    }
    if (from == null || to == null) {
      throw FeeException.validation("readingFrom", "Both meter readings are required for " + type + ".");
    }
    if (from < 0 || to < 0) {
      throw FeeException.validation("readingFrom", "A reading must not be negative.");
    }
    if (to < from) {
      throw FeeException.validation("readingTo", "readingTo must not be below readingFrom.");
    }
  }

  private static String requireReason(String raw) {
    String reason = raw == null ? "" : raw.trim();
    if (reason.isEmpty()) throw FeeException.validation("reason", "A reason is required.");
    return reason;
  }

  private FeeException notFound() {
    return FeeException.notFound("No utility notice exists for this id.");
  }
}
