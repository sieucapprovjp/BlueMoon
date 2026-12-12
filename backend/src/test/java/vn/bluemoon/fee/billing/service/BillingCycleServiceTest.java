package vn.bluemoon.fee.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import vn.bluemoon.fee.billing.BillingPreviewWarningCode;
import vn.bluemoon.fee.billing.dto.BillingCycleConfirmRequest;
import vn.bluemoon.fee.billing.dto.BillingCycleResponse;
import vn.bluemoon.fee.billing.dto.BillingRateSnapshot;
import vn.bluemoon.fee.billing.reference.ApartmentBillingReferenceService;
import vn.bluemoon.fee.billing.reference.BillingSubject;
import vn.bluemoon.fee.billing.repository.BillingCycleRepository;
import vn.bluemoon.fee.billing.repository.MandatoryChargeRepository;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.FeeCode;

@ExtendWith(MockitoExtension.class)
class BillingCycleServiceTest {
  private static final LocalDate MONTH = LocalDate.of(2027, 1, 1);
  private static final UUID SERVICE_RATE = UUID.randomUUID();
  private static final UUID MANAGEMENT_RATE = UUID.randomUUID();

  @Mock BillingCycleRepository cycles;
  @Mock MandatoryChargeRepository charges;
  @Mock ApartmentBillingReferenceService apartments;

  private BillingCycleService service() {
    return new BillingCycleService(cycles, charges, apartments,
        Clock.fixed(Instant.parse("2027-01-10T00:00:00Z"), ZoneOffset.UTC));
  }

  private void rates() {
    when(cycles.effectiveRate(FeeCode.SERVICE_FEE, MONTH)).thenReturn(Optional.of(
        new BillingRateSnapshot(FeeCode.SERVICE_FEE, SERVICE_RATE, 2505, MONTH)));
    when(cycles.effectiveRate(FeeCode.MANAGEMENT_FEE, MONTH)).thenReturn(Optional.of(
        new BillingRateSnapshot(FeeCode.MANAGEMENT_FEE, MANAGEMENT_RATE, 7000, MONTH)));
  }

  private BillingSubject subject(UUID owner) {
    return new BillingSubject(UUID.randomUUID(), "A-0101", new BigDecimal("50.10"), owner);
  }

  private BillingCycleConfirmRequest request(LocalDate month, LocalDate dueDate) {
    BillingCycleConfirmRequest request = new BillingCycleConfirmRequest();
    request.setMonth(month);
    request.setDueDate(dueDate);
    return request;
  }

  private BillingCycleResponse cycle(UUID id) {
    return new BillingCycleResponse(id, MONTH, LocalDate.of(2027, 1, 15),
        Instant.parse("2027-01-05T00:00:00Z"), 2, 476201);
  }

  @Test
  void roundsAreaTimesRateHalfUpToWholeVnd() {
    assertThat(BillingCycleService.amountDue(new BigDecimal("50.10"), 2505)).isEqualTo(125501);
    assertThat(BillingCycleService.amountDue(new BigDecimal("50.10"), 7000)).isEqualTo(350700);
  }

  @Test
  void previewComputesBothChargesAndReportsOwnerlessApartments() {
    rates();
    UUID owner = UUID.randomUUID();
    BillingSubject owned = subject(owner);
    BillingSubject ownerless = subject(null);
    when(apartments.nonRetiredOn(MONTH)).thenReturn(List.of(owned, ownerless));

    var preview = service().preview(MONTH);

    assertThat(preview.month()).isEqualTo(MONTH);
    assertThat(preview.rates()).hasSize(2);
    assertThat(preview.apartments()).hasSize(1);
    assertThat(preview.apartments().get(0).ownerPersonId()).isEqualTo(owner);
    assertThat(preview.apartments().get(0).charges()).hasSize(2);
    assertThat(preview.apartments().get(0).charges().get(0).amountDue()).isEqualTo(125501);
    assertThat(preview.apartments().get(0).charges().get(1).amountDue()).isEqualTo(350700);
    assertThat(preview.apartments().get(0).totalAmountDue()).isEqualTo(476201);
    assertThat(preview.totals()).allMatch(total -> total.chargeCount() == 1L);
    assertThat(preview.warnings()).hasSize(1);
    assertThat(preview.warnings().get(0).code())
        .isEqualTo(BillingPreviewWarningCode.APARTMENT_WITHOUT_OWNER);
  }

  @Test
  void previewRequiresBothFixedFeeRates() {
    when(cycles.effectiveRate(FeeCode.SERVICE_FEE, MONTH)).thenReturn(Optional.of(
        new BillingRateSnapshot(FeeCode.SERVICE_FEE, SERVICE_RATE, 2505, MONTH)));
    when(cycles.effectiveRate(FeeCode.MANAGEMENT_FEE, MONTH)).thenReturn(Optional.empty());

    FeeException ex = assertThrows(FeeException.class, () -> service().preview(MONTH));

    assertThat(ex.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(ex.code()).isEqualTo("FEE_RATE_MISSING");
    assertThat(ex.details()).hasSize(1);
    assertThat(ex.details().get(0).field()).isEqualTo("feeCode");
  }

  @Test
  void confirmReturnsTheExistingCycleWithoutCreatingCharges() {
    UUID id = UUID.randomUUID();
    when(cycles.findByMonth(MONTH)).thenReturn(Optional.of(cycle(id)));

    var result = service().confirm(request(MONTH, LocalDate.of(2027, 1, 20)));

    assertThat(result.created()).isFalse();
    assertThat(result.cycle().id()).isEqualTo(id);
    verify(cycles, never()).insertIfAbsent(any(), any());
    verify(charges, never()).insert(any(), any(), any(), any(), any(), any(), anyLong(),
        anyLong(), any());
  }

  @Test
  void confirmRejectsOwnerlessApartmentsWithDetails() {
    when(cycles.findByMonth(MONTH)).thenReturn(Optional.empty());
    rates();
    when(apartments.nonRetiredOn(MONTH)).thenReturn(List.of(subject(null)));

    FeeException ex = assertThrows(FeeException.class,
        () -> service().confirm(request(MONTH, LocalDate.of(2027, 1, 15))));

    assertThat(ex.code()).isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(ex.details()).hasSize(1);
    assertThat(ex.details().get(0).message()).isEqualTo("A-0101");
    verify(cycles, never()).insertIfAbsent(any(), any());
  }

  @Test
  void confirmCreatesTwoSnapshotChargesForEveryOwnedApartment() {
    UUID cycleId = UUID.randomUUID();
    UUID apartmentId = UUID.randomUUID();
    UUID owner = UUID.randomUUID();
    BillingSubject owned = new BillingSubject(
        apartmentId, "A-0101", new BigDecimal("50.10"), owner);
    when(cycles.findByMonth(MONTH)).thenReturn(Optional.empty());
    rates();
    when(apartments.nonRetiredOn(MONTH)).thenReturn(List.of(owned));
    when(cycles.insertIfAbsent(MONTH, LocalDate.of(2027, 1, 15)))
        .thenReturn(Optional.of(cycleId));
    when(cycles.findById(cycleId)).thenReturn(Optional.of(cycle(cycleId)));

    var result = service().confirm(request(MONTH, LocalDate.of(2027, 1, 15)));

    assertThat(result.created()).isTrue();
    assertThat(result.cycle().id()).isEqualTo(cycleId);
    verify(charges).insert(eq(cycleId), eq(apartmentId), eq(owner), eq(SERVICE_RATE),
        eq(FeeCode.SERVICE_FEE), any(BigDecimal.class), eq(2505L), eq(125501L), isNull());
    verify(charges).insert(eq(cycleId), eq(apartmentId), eq(owner), eq(MANAGEMENT_RATE),
        eq(FeeCode.MANAGEMENT_FEE), any(BigDecimal.class), eq(7000L), eq(350700L), isNull());
  }

  @Test
  void confirmReturnsTheConcurrentCycleWhenItsInsertLosesTheRace() {
    UUID id = UUID.randomUUID();
    when(cycles.findByMonth(MONTH)).thenReturn(Optional.empty(), Optional.of(cycle(id)));
    rates();
    when(apartments.nonRetiredOn(MONTH)).thenReturn(List.of(subject(UUID.randomUUID())));
    when(cycles.insertIfAbsent(MONTH, LocalDate.of(2027, 1, 15))).thenReturn(Optional.empty());

    var result = service().confirm(request(MONTH, LocalDate.of(2027, 1, 15)));

    assertThat(result.created()).isFalse();
    assertThat(result.cycle().id()).isEqualTo(id);
  }

  @Test
  void validatesMonthsAndDueDates() {
    assertThrows(FeeException.class,
        () -> service().preview(LocalDate.of(2027, 1, 2)));
    assertThrows(FeeException.class,
        () -> service().confirm(request(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 15))));
    assertThrows(FeeException.class,
        () -> service().confirm(request(MONTH, LocalDate.of(2026, 12, 31))));
    assertThrows(FeeException.class, () -> service().confirm(request(MONTH, null)));
  }

  @Test
  void listUsesTheDefaultDescendingMonthOrderAndValidatesRanges() {
    when(cycles.count(null, null)).thenReturn(0L);
    when(cycles.findAll(eq(null), eq(null), any(), anyInt(), anyLong()))
        .thenReturn(List.of());

    service().list(null, null, PageRequest.of(0, 20));

    var sort = org.mockito.ArgumentCaptor.forClass(Sort.class);
    verify(cycles).findAll(eq(null), eq(null), sort.capture(), anyInt(), anyLong());
    assertThat(sort.getValue().getOrderFor("billingMonth").isDescending()).isTrue();

    assertThrows(FeeException.class,
        () -> service().list(LocalDate.of(2027, 1, 2), null, PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service().list(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 1, 1),
            PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service().list(null, null, PageRequest.of(0, 20, Sort.by("unknown"))));
    assertThrows(FeeException.class,
        () -> service().list(null, null, PageRequest.of(0, 101)));
    assertThrows(FeeException.class,
        () -> service().list(null, null, PageRequest.of(0, 20,
            Sort.by(Sort.Order.asc("billingMonth"), Sort.Order.asc("dueDate")))));
  }

  @Test
  void getRejectsAMissingCycle() {
    when(cycles.findById(any())).thenReturn(Optional.empty());
    FeeException ex = assertThrows(FeeException.class, () -> service().get(UUID.randomUUID()));
    assertThat(ex.status()).isEqualTo(HttpStatus.NOT_FOUND);
  }
}
