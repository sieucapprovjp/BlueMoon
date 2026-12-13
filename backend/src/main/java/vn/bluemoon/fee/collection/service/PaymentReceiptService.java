package vn.bluemoon.fee.collection.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
import vn.bluemoon.common.security.CurrentActor;
import vn.bluemoon.fee.collection.dto.PaymentAllocationRequest;
import vn.bluemoon.fee.collection.dto.PaymentReceiptCreateRequest;
import vn.bluemoon.fee.collection.dto.PaymentReceiptListResponse;
import vn.bluemoon.fee.collection.dto.PaymentReceiptResponse;
import vn.bluemoon.fee.collection.dto.ReceiptReverseRequest;
import vn.bluemoon.fee.collection.reference.CollectionReferenceRepository;
import vn.bluemoon.fee.collection.repository.LockedPaymentCharge;
import vn.bluemoon.fee.collection.repository.PaymentReceiptRepository;
import vn.bluemoon.fee.collection.repository.ReceiptFilter;
import vn.bluemoon.fee.common.FeeException;

/** E3: immutable mandatory-fee receipts, allocation lines, and one-time reversals (FR-PAY-001 to 003, 005). */
@Service
public class PaymentReceiptService {
  private static final Set<String> SORT_FIELDS = Set.of("paidAt", "receiptNumber", "totalAmount");

  private final PaymentReceiptRepository repository;
  private final CollectionReferenceRepository reference;
  private final Clock clock;

  @Autowired
  public PaymentReceiptService(PaymentReceiptRepository repository,
      CollectionReferenceRepository reference) {
    this(repository, reference, Clock.systemUTC());
  }

  PaymentReceiptService(PaymentReceiptRepository repository, CollectionReferenceRepository reference,
      Clock clock) {
    this.repository = repository;
    this.reference = reference;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public PaymentReceiptListResponse list(String receiptNumber, String paymentMethod, String status,
      LocalDate paidFrom, LocalDate paidTo, Pageable pageable) {
    ReceiptFilter filter = new ReceiptFilter(ReceiptRules.parseNumber(receiptNumber),
        ReceiptRules.parseMethod(paymentMethod), ReceiptRules.parseStatus(status), paidFrom,
        paidTo, null, null);
    ReceiptRules.checkRange(paidFrom, paidTo);
    Sort sort = ReceiptRules.safeSort(pageable, SORT_FIELDS);
    long total = repository.count(filter);
    List<PaymentReceiptResponse> items = repository.findAll(filter, sort, pageable.getPageSize(),
        pageable.getOffset());
    return new PaymentReceiptListResponse(items, pageable.getPageNumber(), pageable.getPageSize(),
        total, ReceiptRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional(readOnly = true)
  public PaymentReceiptResponse get(UUID id) {
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No payment receipt exists for this id."));
  }

  @Transactional
  public PaymentReceiptResponse create(PaymentReceiptCreateRequest request) {
    UUID actor = CurrentActor.accountIdOrNull();
    if (actor == null) throw FeeException.unauthenticated();

    String payerName = ReceiptRules.requiredText("payerName", request.getPayerName(), "A payer name");
    String paymentReference = ReceiptRules.optionalText("paymentReference", request.getPaymentReference());
    String note = ReceiptRules.optionalText("note", request.getNote());
    Instant paidAt = ReceiptRules.resolvePaidAt(request.getPaidAt(), clock);

    List<PaymentAllocationRequest> lines = request.getAllocations();
    Set<UUID> chargeIds = new HashSet<>();
    long sum = 0;
    for (int i = 0; i < lines.size(); i++) {
      PaymentAllocationRequest line = lines.get(i);
      if (!chargeIds.add(line.getMandatoryChargeId())) {
        throw FeeException.validation("allocations[" + i + "].mandatoryChargeId",
            "A charge may appear only once per receipt.");
      }
      sum += line.getAmount();
    }
    if (sum != request.getTotalAmount()) {
      throw FeeException.unprocessable("ALLOCATION_TOTAL_MISMATCH", "totalAmount",
          "The allocation lines add up to " + sum + " but totalAmount is "
              + request.getTotalAmount() + ".");
    }
    if (request.getPayerPersonId() != null && !this.reference.personExists(request.getPayerPersonId())) {
      throw FeeException.validation("payerPersonId", "No person exists for this id.");
    }

    Map<UUID, LockedPaymentCharge> locked = new HashMap<>();
    for (LockedPaymentCharge charge : repository.lockCharges(chargeIds)) {
      locked.put(charge.id(), charge);
    }
    for (int i = 0; i < lines.size(); i++) {
      if (!locked.containsKey(lines.get(i).getMandatoryChargeId())) {
        throw FeeException.validation("allocations[" + i + "].mandatoryChargeId",
            "No mandatory charge exists for this id.");
      }
    }
    for (int i = 0; i < lines.size(); i++) {
      if (!locked.get(lines.get(i).getMandatoryChargeId()).active()) {
        throw FeeException.conflict("CHARGE_NOT_PAYABLE",
            "allocations[" + i + "].mandatoryChargeId", "A voided charge cannot be paid.");
      }
    }
    Map<UUID, Long> paid = repository.netPaidByCharge(chargeIds);
    List<ApiError.Detail> overpaid = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      PaymentAllocationRequest line = lines.get(i);
      long outstanding = locked.get(line.getMandatoryChargeId()).amountDue()
          - paid.getOrDefault(line.getMandatoryChargeId(), 0L);
      if (line.getAmount() > outstanding) {
        overpaid.add(new ApiError.Detail("allocations[" + i + "].amount",
            "ALLOCATION_EXCEEDS_OUTSTANDING",
            "The charge has " + Math.max(outstanding, 0) + " VND outstanding."));
      }
    }
    if (!overpaid.isEmpty()) {
      throw FeeException.conflict("ALLOCATION_EXCEEDS_OUTSTANDING",
          "A line is larger than the outstanding amount of its charge.", overpaid);
    }

    UUID receiptId = repository.insertReceipt(request.getTotalAmount(), paidAt,
        request.getPaymentMethod(), paymentReference, payerName, request.getPayerPersonId(), actor, note);
    for (PaymentAllocationRequest line : lines) {
      repository.insertAllocation(receiptId, line.getMandatoryChargeId(), line.getAmount());
    }
    return get(receiptId);
  }

  @Transactional
  public PaymentReceiptResponse reverse(UUID id, ReceiptReverseRequest request) {
    UUID actor = CurrentActor.accountIdOrNull();
    if (actor == null) throw FeeException.unauthenticated();
    String reason = ReceiptRules.requiredText("reason", request.getReason(), "A reversal reason");
    if (!repository.lockReceipt(id)) {
      throw FeeException.notFound("No payment receipt exists for this id.");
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
