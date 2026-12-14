package vn.bluemoon.fee.utility.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.utility.dto.UtilityChargeListResponse;
import vn.bluemoon.fee.utility.dto.UtilityChargeResponse;
import vn.bluemoon.fee.utility.repository.UtilityChargeRepository;
import vn.bluemoon.fee.utility.repository.UtilityChargeRepository.Filter;

/** Read side of utility charges; corrections happen through their notice (ADR-020). */
@Service
public class UtilityChargeService {
  private static final Set<String> SORT_FIELDS = Set.of(
      "serviceMonth", "apartmentCode", "utilityType", "amountDue");

  private final UtilityChargeRepository charges;
  private final Clock clock;

  @Autowired
  public UtilityChargeService(UtilityChargeRepository charges) {
    this(charges, Clock.systemUTC());
  }

  UtilityChargeService(UtilityChargeRepository charges, Clock clock) {
    this.charges = charges;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public UtilityChargeListResponse list(LocalDate serviceMonth, String utilityType, String status,
      String paymentStatus, UUID apartmentId, Pageable pageable) {
    FeeListRules.optionalMonth("serviceMonth", serviceMonth);
    Filter filter = new Filter(serviceMonth,
        FeeListRules.parseOptional(UtilityType.class, "utilityType", utilityType),
        FeeListRules.parseOptional(MandatoryChargeLifecycleStatus.class, "status", status),
        FeeListRules.parseOptional(MandatoryChargePaymentStatus.class, "paymentStatus", paymentStatus),
        apartmentId);
    Sort sort = FeeListRules.safeSort(pageable, SORT_FIELDS, Sort.by(Sort.Order.desc("serviceMonth")));
    LocalDate today = FeeListRules.businessDate(clock);
    long total = charges.count(filter, today);
    List<UtilityChargeResponse> items = charges.findAll(filter, today, sort, pageable.getPageSize(),
        pageable.getOffset());
    return new UtilityChargeListResponse(items, pageable.getPageNumber(), pageable.getPageSize(), total,
        FeeListRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional(readOnly = true)
  public UtilityChargeResponse get(UUID id) {
    return charges.findById(id, FeeListRules.businessDate(clock))
        .orElseThrow(() -> FeeException.notFound("No utility charge exists for this id."));
  }
}
