package vn.bluemoon.fee.collection.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
import vn.bluemoon.fee.collection.ChargeFamily;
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

/** E3: immutable receipts over mandatory, parking and utility charges, allocation lines, and one-time reversals (FR-PAY-001 to 003, 005). */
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
    ChargeFamily[] families = new ChargeFamily[lines.size()];
    UUID[] ids = new UUID[lines.size()];
    Map<ChargeFamily, Set<UUID>> chargeIds = new EnumMap<>(ChargeFamily.class);
    for (ChargeFamily family : ChargeFamily.values()) chargeIds.put(family, new HashSet<>());
    long sum = 0;
    for (int i = 0; i < lines.size(); i++) {
      PaymentAllocationRequest line = lines.get(i);
      int supplied = (line.getMandatoryChargeId() == null ? 0 : 1)
          + (line.getParkingChargeId() == null ? 0 : 1) + (line.getUtilityChargeId() == null ? 0 : 1);
      if (supplied != 1) {
        throw FeeException.validation("allocations[" + i + "]",
            "Exactly one of mandatoryChargeId, parkingChargeId, and utilityChargeId is required.");
      }
      if (line.getMandatoryChargeId() != null) {
        families[i] = ChargeFamily.MANDATORY;
        ids[i] = line.getMandatoryChargeId();
      } else if (line.getParkingChargeId() != null) {
        families[i] = ChargeFamily.PARKING;
        ids[i] = line.getParkingChargeId();
      } else {
        families[i] = ChargeFamily.UTILITY;
        ids[i] = line.getUtilityChargeId();
      }
      if (!chargeIds.get(families[i]).add(ids[i])) {
        throw FeeException.validation("allocations[" + i + "]." + field(families[i]),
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

    // Fixed family order (mandatory, parking, utility) and id order inside a family keep two
    // concurrent receipts from deadlocking.
    Map<ChargeFamily, Map<UUID, LockedPaymentCharge>> locked = new EnumMap<>(ChargeFamily.class);
    Map<ChargeFamily, Map<UUID, Long>> paid = new EnumMap<>(ChargeFamily.class);
    for (ChargeFamily family : ChargeFamily.values()) {
      Map<UUID, LockedPaymentCharge> rows = new HashMap<>();
      if (chargeIds.get(family).isEmpty()) {
        locked.put(family, rows);
        continue;
      }
      for (LockedPaymentCharge charge : repository.lockCharges(family, chargeIds.get(family))) {
        rows.put(charge.id(), charge);
      }
      locked.put(family, rows);
    }
    for (int i = 0; i < lines.size(); i++) {
      if (!locked.get(families[i]).containsKey(ids[i])) {
        throw FeeException.validation("allocations[" + i + "]." + field(families[i]),
            "No " + families[i].name().toLowerCase(Locale.ROOT) + " charge exists for this id.");
      }
    }
    for (int i = 0; i < lines.size(); i++) {
      if (!locked.get(families[i]).get(ids[i]).active()) {
        throw FeeException.conflict("CHARGE_NOT_PAYABLE",
            "allocations[" + i + "]." + field(families[i]), "A voided charge cannot be paid.");
      }
    }
    for (ChargeFamily family : ChargeFamily.values()) {
      paid.put(family, chargeIds.get(family).isEmpty() ? Map.of()
          : repository.netPaidByCharge(family, chargeIds.get(family)));
    }
    List<ApiError.Detail> overpaid = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      long outstanding = locked.get(families[i]).get(ids[i]).amountDue()
          - paid.get(families[i]).getOrDefault(ids[i], 0L);
      if (lines.get(i).getAmount() > outstanding) {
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
    for (int i = 0; i < lines.size(); i++) {
      repository.insertAllocation(receiptId, families[i], ids[i], lines.get(i).getAmount());
    }
    return get(receiptId);
  }

  private static String field(ChargeFamily family) {
    return switch (family) {
      case MANDATORY -> "mandatoryChargeId";
      case PARKING -> "parkingChargeId";
      case UTILITY -> "utilityChargeId";
    };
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
