package vn.bluemoon.fee.collection.service;

import java.time.Clock;
import java.time.Instant;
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
import vn.bluemoon.common.security.CurrentActor;
import vn.bluemoon.fee.collection.dto.ContributionReceiptCreateRequest;
import vn.bluemoon.fee.collection.dto.ContributionReceiptListResponse;
import vn.bluemoon.fee.collection.dto.ContributionReceiptResponse;
import vn.bluemoon.fee.collection.dto.ReceiptReverseRequest;
import vn.bluemoon.fee.collection.reference.CollectionReferenceRepository;
import vn.bluemoon.fee.collection.reference.ContributionReference;
import vn.bluemoon.fee.collection.repository.ContributionReceiptRepository;
import vn.bluemoon.fee.collection.repository.ReceiptFilter;
import vn.bluemoon.fee.common.FeeException;

/** E3: voluntary-contribution receipts bound to one campaign and one occupying household (FR-PAY-004). */
@Service
public class ContributionReceiptService {
  private static final Set<String> SORT_FIELDS = Set.of("paidAt", "receiptNumber", "amount");

  private final ContributionReceiptRepository repository;
  private final CollectionReferenceRepository reference;
  private final Clock clock;

  @Autowired
  public ContributionReceiptService(ContributionReceiptRepository repository,
      CollectionReferenceRepository reference) {
    this(repository, reference, Clock.systemUTC());
  }

  ContributionReceiptService(ContributionReceiptRepository repository,
      CollectionReferenceRepository reference, Clock clock) {
    this.repository = repository;
    this.reference = reference;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ContributionReceiptListResponse list(String receiptNumber, UUID campaignId,
      UUID householdId, String paymentMethod, String status, LocalDate paidFrom, LocalDate paidTo,
      Pageable pageable) {
    ReceiptFilter filter = new ReceiptFilter(ReceiptRules.parseNumber(receiptNumber),
        ReceiptRules.parseMethod(paymentMethod), ReceiptRules.parseStatus(status), paidFrom,
        paidTo, campaignId, householdId);
    ReceiptRules.checkRange(paidFrom, paidTo);
    Sort sort = ReceiptRules.safeSort(pageable, SORT_FIELDS);
    long total = repository.count(filter);
    List<ContributionReceiptResponse> items = repository.findAll(filter, sort,
        pageable.getPageSize(), pageable.getOffset());
    return new ContributionReceiptListResponse(items, pageable.getPageNumber(),
        pageable.getPageSize(), total, ReceiptRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional(readOnly = true)
  public ContributionReceiptResponse get(UUID id) {
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No contribution receipt exists for this id."));
  }

  @Transactional
  public ContributionReceiptResponse create(ContributionReceiptCreateRequest request) {
    UUID actor = CurrentActor.accountIdOrNull();
    if (actor == null) throw FeeException.unauthenticated();

    String payerName = ReceiptRules.requiredText("payerName", request.getPayerName(), "A payer name");
    String paymentReference = ReceiptRules.optionalText("paymentReference", request.getPaymentReference());
    String note = ReceiptRules.optionalText("note", request.getNote());
    Instant paidAt = ReceiptRules.resolvePaidAt(request.getPaidAt(), clock);
    LocalDate paidOn = ReceiptRules.businessDate(paidAt);

    if (request.getPayerPersonId() != null && !reference.personExists(request.getPayerPersonId())) {
      throw FeeException.validation("payerPersonId", "No person exists for this id.");
    }
    ContributionReference.Campaign campaign = reference.lockCampaignShared(request.getCampaignId())
        .orElseThrow(() -> FeeException.validation("campaignId", "No campaign exists for this id."));
    if (!reference.householdExists(request.getHouseholdId())) {
      throw FeeException.validation("householdId", "No household exists for this id.");
    }
    if (!"ACTIVE".equals(campaign.status())) {
      throw FeeException.conflict("CAMPAIGN_NOT_ACTIVE", "campaignId",
          "Only an ACTIVE campaign accepts contribution receipts.");
    }
    if (paidOn.isBefore(campaign.startDate()) || paidOn.isAfter(campaign.endDate())) {
      throw FeeException.unprocessable("CONTRIBUTION_OUTSIDE_CAMPAIGN_PERIOD", "paidAt",
          "The payment date " + paidOn + " is outside the campaign period "
              + campaign.startDate() + " to " + campaign.endDate() + ".");
    }
    ContributionReference.Occupancy occupancy = reference
        .occupancyOn(request.getHouseholdId(), paidOn)
        .orElseThrow(() -> FeeException.unprocessable("CONTRIBUTION_OUTSIDE_OCCUPANCY",
            "householdId", "The household does not occupy an apartment on " + paidOn + "."));

    UUID id = repository.insert(campaign.id(), occupancy.id(), request.getAmount(), paidAt,
        request.getPaymentMethod(), paymentReference, payerName, request.getPayerPersonId(), actor,
        note);
    return get(id);
  }

  @Transactional
  public ContributionReceiptResponse reverse(UUID id, ReceiptReverseRequest request) {
    UUID actor = CurrentActor.accountIdOrNull();
    if (actor == null) throw FeeException.unauthenticated();
    String reason = ReceiptRules.requiredText("reason", request.getReason(), "A reversal reason");
    if (!repository.lockReceipt(id)) {
      throw FeeException.notFound("No contribution receipt exists for this id.");
    }
    if (repository.isReversed(id)) {
      throw FeeException.conflict("RECEIPT_ALREADY_REVERSED", "The receipt is already reversed.");
    }
    try {
      repository.insertReversal(id, reason, actor);
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict("RECEIPT_ALREADY_REVERSED", "The receipt is already reversed.");
    }
    return get(id);
  }
}
