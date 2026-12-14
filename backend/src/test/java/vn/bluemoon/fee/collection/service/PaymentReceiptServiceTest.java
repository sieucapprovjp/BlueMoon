package vn.bluemoon.fee.collection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.fee.collection.ChargeFamily;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;
import vn.bluemoon.fee.collection.dto.PaymentAllocationRequest;
import vn.bluemoon.fee.collection.dto.PaymentReceiptCreateRequest;
import vn.bluemoon.fee.collection.dto.PaymentReceiptResponse;
import vn.bluemoon.fee.collection.dto.ReceiptReverseRequest;
import vn.bluemoon.fee.collection.reference.CollectionReferenceRepository;
import vn.bluemoon.fee.collection.repository.LockedPaymentCharge;
import vn.bluemoon.fee.collection.repository.PaymentReceiptRepository;
import vn.bluemoon.fee.common.FeeException;

@ExtendWith(MockitoExtension.class)
class PaymentReceiptServiceTest {
  private static final Instant NOW = Instant.parse("2027-01-10T03:00:00Z");
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID CHARGE_A = UUID.randomUUID();
  private static final UUID CHARGE_B = UUID.randomUUID();

  @Mock PaymentReceiptRepository repository;
  @Mock CollectionReferenceRepository reference;

  private PaymentReceiptService service() {
    return new PaymentReceiptService(repository, reference, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @BeforeEach
  void signIn() {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
        new AuthenticatedAccount(ACTOR, "STAFF", UUID.randomUUID()), null, List.of()));
  }

  @AfterEach
  void signOut() {
    SecurityContextHolder.clearContext();
  }

  private PaymentAllocationRequest line(UUID charge, long amount) {
    PaymentAllocationRequest line = new PaymentAllocationRequest();
    line.setMandatoryChargeId(charge);
    line.setAmount(amount);
    return line;
  }

  private PaymentReceiptCreateRequest request(long total, PaymentAllocationRequest... lines) {
    PaymentReceiptCreateRequest request = new PaymentReceiptCreateRequest();
    request.setTotalAmount(total);
    request.setPaymentMethod(PaymentMethod.CASH);
    request.setPayerName("  Nguyễn Văn An  ");
    request.setAllocations(List.of(lines));
    return request;
  }

  private PaymentReceiptResponse stored(UUID id) {
    return new PaymentReceiptResponse(id, "PAY-0000000001", 100000, NOW, PaymentMethod.CASH, null,
        "Nguyễn Văn An", null, ACTOR, null, ReceiptStatus.EFFECTIVE, List.of(), null, NOW);
  }

  private FeeException thrown(Runnable action) {
    return assertThrows(FeeException.class, action::run);
  }

  @Test
  void createsReceiptWithTrimmedPayerAndOneAllocationPerLine() {
    UUID receipt = UUID.randomUUID();
    when(repository.lockCharges(eq(ChargeFamily.MANDATORY), any())).thenReturn(List.of(
        new LockedPaymentCharge(CHARGE_A, true, 125501),
        new LockedPaymentCharge(CHARGE_B, true, 350700)));
    when(repository.netPaidByCharge(eq(ChargeFamily.MANDATORY), any())).thenReturn(Map.of(CHARGE_A, 25501L));
    when(repository.insertReceipt(eq(450700L), eq(NOW), eq(PaymentMethod.CASH), eq(null),
        eq("Nguyễn Văn An"), eq(null), eq(ACTOR), eq(null))).thenReturn(receipt);
    when(repository.findById(receipt)).thenReturn(Optional.of(stored(receipt)));

    PaymentReceiptResponse response =
        service().create(request(450700, line(CHARGE_A, 100000), line(CHARGE_B, 350700)));

    assertThat(response.id()).isEqualTo(receipt);
    verify(repository).insertAllocation(receipt, ChargeFamily.MANDATORY, CHARGE_A, 100000);
    verify(repository).insertAllocation(receipt, ChargeFamily.MANDATORY, CHARGE_B, 350700);
  }

  @Test
  void payingTheExactOutstandingAmountIsAllowedButNotOneMore() {
    when(repository.lockCharges(eq(ChargeFamily.MANDATORY), any()))
        .thenReturn(List.of(new LockedPaymentCharge(CHARGE_A, true, 125501)));
    when(repository.netPaidByCharge(eq(ChargeFamily.MANDATORY), any())).thenReturn(Map.of(CHARGE_A, 25501L));

    FeeException overpaid = thrown(() -> service().create(request(100001, line(CHARGE_A, 100001))));

    assertThat(overpaid.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(overpaid.code()).isEqualTo("ALLOCATION_EXCEEDS_OUTSTANDING");
    assertThat(overpaid.details()).hasSize(1);
    assertThat(overpaid.details().get(0).field()).isEqualTo("allocations[0].amount");
    verify(repository, never()).insertReceipt(anyLong(), any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  void rejectsAllocationSumThatDiffersFromTheTotal() {
    FeeException mismatch = thrown(() -> service().create(
        request(100000, line(CHARGE_A, 60000), line(CHARGE_B, 30000))));

    assertThat(mismatch.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(mismatch.code()).isEqualTo("ALLOCATION_TOTAL_MISMATCH");
    verify(repository, never()).lockCharges(any(), any());
  }

  @Test
  void rejectsTheSameChargeTwiceInOneReceipt() {
    FeeException duplicate = thrown(() -> service().create(
        request(100, line(CHARGE_A, 50), line(CHARGE_A, 50))));

    assertThat(duplicate.code()).isEqualTo("VALIDATION_FAILED");
    assertThat(duplicate.field()).isEqualTo("allocations[1].mandatoryChargeId");
  }

  @Test
  void rejectsUnknownChargeAndVoidedCharge() {
    when(repository.lockCharges(eq(ChargeFamily.MANDATORY), any())).thenReturn(List.of());
    FeeException unknown = thrown(() -> service().create(request(100, line(CHARGE_A, 100))));
    assertThat(unknown.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(unknown.field()).isEqualTo("allocations[0].mandatoryChargeId");

    when(repository.lockCharges(eq(ChargeFamily.MANDATORY), any()))
        .thenReturn(List.of(new LockedPaymentCharge(CHARGE_A, false, 125501)));
    FeeException voided = thrown(() -> service().create(request(100, line(CHARGE_A, 100))));
    assertThat(voided.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(voided.code()).isEqualTo("CHARGE_NOT_PAYABLE");
  }

  @Test
  void rejectsBlankPayerFutureDateAndUnknownPayerPerson() {
    PaymentReceiptCreateRequest blank = request(100, line(CHARGE_A, 100));
    blank.setPayerName("   ");
    assertThat(thrown(() -> service().create(blank)).field()).isEqualTo("payerName");

    PaymentReceiptCreateRequest future = request(100, line(CHARGE_A, 100));
    future.setPaidAt(NOW.plusSeconds(3600));
    assertThat(thrown(() -> service().create(future)).field()).isEqualTo("paidAt");

    PaymentReceiptCreateRequest person = request(100, line(CHARGE_A, 100));
    person.setPayerPersonId(UUID.randomUUID());
    when(reference.personExists(person.getPayerPersonId())).thenReturn(false);
    assertThat(thrown(() -> service().create(person)).field()).isEqualTo("payerPersonId");

    PaymentReceiptCreateRequest reference = request(100, line(CHARGE_A, 100));
    reference.setPaymentReference("  ");
    assertThat(thrown(() -> service().create(reference)).field()).isEqualTo("paymentReference");
  }

  @Test
  void acceptsAPaymentStampedWithinClockSkew() {
    UUID receipt = UUID.randomUUID();
    PaymentReceiptCreateRequest slightlyAhead = request(100, line(CHARGE_A, 100));
    slightlyAhead.setPaidAt(NOW.plusSeconds(120));
    when(repository.lockCharges(eq(ChargeFamily.MANDATORY), any()))
        .thenReturn(List.of(new LockedPaymentCharge(CHARGE_A, true, 100)));
    when(repository.netPaidByCharge(eq(ChargeFamily.MANDATORY), any())).thenReturn(Map.of());
    when(repository.insertReceipt(eq(100L), eq(NOW.plusSeconds(120)), any(), any(), any(), any(),
        any(), any())).thenReturn(receipt);
    when(repository.findById(receipt)).thenReturn(Optional.of(stored(receipt)));

    assertThat(service().create(slightlyAhead).id()).isEqualTo(receipt);
  }

  private PaymentAllocationRequest parkingLine(UUID charge, long amount) {
    PaymentAllocationRequest line = new PaymentAllocationRequest();
    line.setParkingChargeId(charge);
    line.setAmount(amount);
    return line;
  }

  private PaymentAllocationRequest utilityLine(UUID charge, long amount) {
    PaymentAllocationRequest line = new PaymentAllocationRequest();
    line.setUtilityChargeId(charge);
    line.setAmount(amount);
    return line;
  }

  @Test
  void allocatesOneReceiptAcrossMandatoryParkingAndUtilityCharges() {
    UUID receipt = UUID.randomUUID();
    UUID parking = UUID.randomUUID();
    UUID utility = UUID.randomUUID();
    when(repository.lockCharges(eq(ChargeFamily.MANDATORY), any()))
        .thenReturn(List.of(new LockedPaymentCharge(CHARGE_A, true, 100000)));
    when(repository.lockCharges(eq(ChargeFamily.PARKING), any()))
        .thenReturn(List.of(new LockedPaymentCharge(parking, true, 70000)));
    when(repository.lockCharges(eq(ChargeFamily.UTILITY), any()))
        .thenReturn(List.of(new LockedPaymentCharge(utility, true, 500000)));
    when(repository.insertReceipt(eq(670000L), eq(NOW), any(), any(), any(), any(), eq(ACTOR), any()))
        .thenReturn(receipt);
    when(repository.findById(receipt)).thenReturn(Optional.of(stored(receipt)));

    service().create(request(670000, line(CHARGE_A, 100000), parkingLine(parking, 70000),
        utilityLine(utility, 500000)));

    verify(repository).insertAllocation(receipt, ChargeFamily.MANDATORY, CHARGE_A, 100000);
    verify(repository).insertAllocation(receipt, ChargeFamily.PARKING, parking, 70000);
    verify(repository).insertAllocation(receipt, ChargeFamily.UTILITY, utility, 500000);
  }

  @Test
  void parkingOverpaymentUsesTheParkingOutstandingAmount() {
    UUID parking = UUID.randomUUID();
    when(repository.lockCharges(eq(ChargeFamily.PARKING), any()))
        .thenReturn(List.of(new LockedPaymentCharge(parking, true, 70000)));
    when(repository.netPaidByCharge(eq(ChargeFamily.PARKING), any())).thenReturn(Map.of(parking, 20000L));

    FeeException overpaid = thrown(() -> service().create(request(60000, parkingLine(parking, 60000))));

    assertThat(overpaid.code()).isEqualTo("ALLOCATION_EXCEEDS_OUTSTANDING");
    assertThat(overpaid.details().get(0).message()).contains("50000");
  }

  @Test
  void rejectsLinesWithNoChargeIdOrMoreThanOne() {
    PaymentAllocationRequest none = new PaymentAllocationRequest();
    none.setAmount(100L);
    FeeException missing = thrown(() -> service().create(request(100, none)));
    assertThat(missing.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(missing.field()).isEqualTo("allocations[0]");

    PaymentAllocationRequest both = line(CHARGE_A, 100);
    both.setParkingChargeId(UUID.randomUUID());
    FeeException several = thrown(() -> service().create(request(100, both)));
    assertThat(several.field()).isEqualTo("allocations[0]");
    verify(repository, never()).lockCharges(any(), any());
  }

  @Test
  void rejectsTheSameParkingChargeTwiceButAllowsTheSameIdInDifferentFamilies() {
    UUID shared = UUID.randomUUID();
    FeeException duplicate = thrown(() -> service().create(
        request(100, parkingLine(shared, 50), parkingLine(shared, 50))));
    assertThat(duplicate.field()).isEqualTo("allocations[1].parkingChargeId");

    FeeException unknown = thrown(() -> service().create(
        request(100, line(shared, 50), parkingLine(shared, 50))));
    assertThat(unknown.field()).isEqualTo("allocations[0].mandatoryChargeId");
  }

  @Test
  void requiresAnAuthenticatedCollector() {
    SecurityContextHolder.clearContext();

    FeeException anonymous = thrown(() -> service().create(request(100, line(CHARGE_A, 100))));

    assertThat(anonymous.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void reversesOnceWithTrimmedReasonAndActor() {
    UUID id = UUID.randomUUID();
    ReceiptReverseRequest request = new ReceiptReverseRequest();
    request.setReason("  Wrong amount  ");
    when(repository.lockReceipt(id)).thenReturn(true);
    when(repository.isReversed(id)).thenReturn(false);
    when(repository.findById(id)).thenReturn(Optional.of(stored(id)));

    service().reverse(id, request);

    verify(repository).insertReversal(id, "Wrong amount", ACTOR);
  }

  @Test
  void rejectsSecondReversalMissingReceiptAndBlankReason() {
    UUID id = UUID.randomUUID();
    ReceiptReverseRequest request = new ReceiptReverseRequest();
    request.setReason("Wrong amount");

    when(repository.lockReceipt(id)).thenReturn(false);
    assertThat(thrown(() -> service().reverse(id, request)).status()).isEqualTo(HttpStatus.NOT_FOUND);

    when(repository.lockReceipt(id)).thenReturn(true);
    when(repository.isReversed(id)).thenReturn(true);
    FeeException again = thrown(() -> service().reverse(id, request));
    assertThat(again.code()).isEqualTo("RECEIPT_ALREADY_REVERSED");

    ReceiptReverseRequest blank = new ReceiptReverseRequest();
    blank.setReason(" ");
    assertThat(thrown(() -> service().reverse(id, blank)).field()).isEqualTo("reason");
  }
}
