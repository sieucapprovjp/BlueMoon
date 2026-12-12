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
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.billing.dto.BillingRateSnapshot;
import vn.bluemoon.fee.billing.dto.ChargeVoidRequest;
import vn.bluemoon.fee.billing.dto.MandatoryChargeResponse;
import vn.bluemoon.fee.billing.reference.ApartmentBillingReferenceService;
import vn.bluemoon.fee.billing.reference.BillingSubject;
import vn.bluemoon.fee.billing.repository.BillingCycleRepository;
import vn.bluemoon.fee.billing.repository.LockedCharge;
import vn.bluemoon.fee.billing.repository.MandatoryChargeRepository;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.FeeCode;

@ExtendWith(MockitoExtension.class)
class MandatoryChargeServiceTest {
  private static final LocalDate MONTH = LocalDate.of(2027, 1, 1);
  private static final LocalDate TODAY = LocalDate.of(2027, 1, 10);

  @Mock MandatoryChargeRepository repository;
  @Mock BillingCycleRepository cycles;
  @Mock ApartmentBillingReferenceService apartments;

  private MandatoryChargeService service() {
    return new MandatoryChargeService(repository, cycles, apartments,
        Clock.fixed(Instant.parse("2027-01-10T00:00:00Z"), ZoneOffset.UTC));
  }

  private LockedCharge locked(UUID id, MandatoryChargeLifecycleStatus status) {
    return new LockedCharge(id, UUID.randomUUID(), MONTH, UUID.randomUUID(), UUID.randomUUID(),
        UUID.randomUUID(), FeeCode.SERVICE_FEE, status);
  }

  private MandatoryChargeResponse charge(UUID id, MandatoryChargeLifecycleStatus status) {
    return new MandatoryChargeResponse(id, UUID.randomUUID(), MONTH, LocalDate.of(2027, 1, 15),
        UUID.randomUUID(), "A-0101", UUID.randomUUID(), UUID.randomUUID(), FeeCode.SERVICE_FEE,
        new BigDecimal("50.10"), 2505, 125501, status,
        MandatoryChargePaymentStatus.UNPAID, 0, 125501, null, null, null,
        Instant.parse("2027-01-05T00:00:00Z"));
  }

  private ChargeVoidRequest reason(String value) {
    ChargeVoidRequest request = new ChargeVoidRequest();
    request.setReason(value);
    return request;
  }

  @Test
  void voidRequiresANonblankReasonAnActiveChargeAndNoEffectiveAllocation() {
    UUID id = UUID.randomUUID();
    assertThrows(FeeException.class, () -> service().voidCharge(id, reason("   ")));

    when(repository.findLockedById(id)).thenReturn(Optional.of(
        locked(id, MandatoryChargeLifecycleStatus.VOID)));
    FeeException alreadyVoid = assertThrows(FeeException.class,
        () -> service().voidCharge(id, reason("Wrong owner")));
    assertThat(alreadyVoid.code()).isEqualTo("CHARGE_ALREADY_VOID");

    when(repository.findLockedById(id)).thenReturn(Optional.of(
        locked(id, MandatoryChargeLifecycleStatus.ACTIVE)));
    when(repository.hasEffectiveAllocation(id)).thenReturn(true);
    FeeException allocated = assertThrows(FeeException.class,
        () -> service().voidCharge(id, reason("Wrong owner")));
    assertThat(allocated.code()).isEqualTo("CHARGE_HAS_EFFECTIVE_ALLOCATION");
    verify(repository, never()).voidCharge(any(), any());
  }

  @Test
  void voidStoresATrimmedReasonAndReturnsTheVoidedCharge() {
    UUID id = UUID.randomUUID();
    when(repository.findLockedById(id)).thenReturn(Optional.of(
        locked(id, MandatoryChargeLifecycleStatus.ACTIVE)));
    when(repository.hasEffectiveAllocation(id)).thenReturn(false);
    when(repository.findById(id, TODAY)).thenReturn(Optional.of(
        charge(id, MandatoryChargeLifecycleStatus.VOID)));

    var result = service().voidCharge(id, reason("  Wrong owner snapshot  "));

    assertThat(result.lifecycleStatus()).isEqualTo(MandatoryChargeLifecycleStatus.VOID);
    verify(repository).voidCharge(id, "Wrong owner snapshot");
  }

  @Test
  void replacementRequiresAVoidChargeAndNoExistingReplacement() {
    UUID id = UUID.randomUUID();
    when(repository.findLockedById(id)).thenReturn(Optional.of(
        locked(id, MandatoryChargeLifecycleStatus.ACTIVE)));
    FeeException active = assertThrows(FeeException.class,
        () -> service().createReplacement(id));
    assertThat(active.code()).isEqualTo("CHARGE_NOT_VOID");

    when(repository.findLockedById(id)).thenReturn(Optional.of(
        locked(id, MandatoryChargeLifecycleStatus.VOID)));
    when(repository.hasReplacement(id)).thenReturn(true);
    FeeException replaced = assertThrows(FeeException.class,
        () -> service().createReplacement(id));
    assertThat(replaced.code()).isEqualTo("CHARGE_ALREADY_REPLACED");
    verify(repository, never()).insert(any(), any(), any(), any(), any(), any(), anyLong(),
        anyLong(), any());
  }

  @Test
  void replacementRecomputesTheSnapshotFromCurrentAreaOwnerAndRate() {
    UUID id = UUID.randomUUID();
    UUID cycleId = UUID.randomUUID();
    UUID apartmentId = UUID.randomUUID();
    UUID owner = UUID.randomUUID();
    UUID rateId = UUID.randomUUID();
    UUID replacementId = UUID.randomUUID();
    when(repository.findLockedById(id)).thenReturn(Optional.of(
        new LockedCharge(id, cycleId, MONTH, apartmentId, owner, UUID.randomUUID(),
            FeeCode.SERVICE_FEE, MandatoryChargeLifecycleStatus.VOID)));
    when(repository.hasReplacement(id)).thenReturn(false);
    when(apartments.lockApartment(apartmentId)).thenReturn(true);
    when(apartments.subject(apartmentId, MONTH)).thenReturn(Optional.of(
        new BillingSubject(apartmentId, "A-0101", new BigDecimal("50.10"), owner)));
    when(cycles.effectiveRate(FeeCode.SERVICE_FEE, MONTH)).thenReturn(Optional.of(
        new BillingRateSnapshot(FeeCode.SERVICE_FEE, rateId, 2505, MONTH)));
    when(repository.insert(cycleId, apartmentId, owner, rateId, FeeCode.SERVICE_FEE,
        new BigDecimal("50.10"), 2505, 125501, id)).thenReturn(replacementId);
    when(repository.findById(replacementId, TODAY)).thenReturn(Optional.of(
        charge(replacementId, MandatoryChargeLifecycleStatus.ACTIVE)));

    var result = service().createReplacement(id);

    assertThat(result.id()).isEqualTo(replacementId);
    verify(repository).insert(cycleId, apartmentId, owner, rateId, FeeCode.SERVICE_FEE,
        new BigDecimal("50.10"), 2505, 125501, id);
  }

  @Test
  void replacementRejectsAnOwnerlessApartment() {
    UUID id = UUID.randomUUID();
    UUID apartmentId = UUID.randomUUID();
    when(repository.findLockedById(id)).thenReturn(Optional.of(
        new LockedCharge(id, UUID.randomUUID(), MONTH, apartmentId, UUID.randomUUID(),
            UUID.randomUUID(), FeeCode.SERVICE_FEE, MandatoryChargeLifecycleStatus.VOID)));
    when(repository.hasReplacement(id)).thenReturn(false);
    when(apartments.lockApartment(apartmentId)).thenReturn(true);
    when(apartments.subject(apartmentId, MONTH)).thenReturn(Optional.of(
        new BillingSubject(apartmentId, "A-0101", new BigDecimal("50.10"), null)));

    FeeException ex = assertThrows(FeeException.class, () -> service().createReplacement(id));

    assertThat(ex.code()).isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(ex.details()).hasSize(1);
    verify(repository, never()).insert(any(), any(), any(), any(), any(), any(), anyLong(),
        anyLong(), any());
  }

  @Test
  void listParsesFiltersUsesTheDefaultOrderAndValidatesInputs() {
    when(repository.count(MONTH, FeeCode.SERVICE_FEE, MandatoryChargeLifecycleStatus.ACTIVE,
        MandatoryChargePaymentStatus.UNPAID, TODAY)).thenReturn(0L);
    when(repository.findAll(eq(MONTH), eq(FeeCode.SERVICE_FEE),
        eq(MandatoryChargeLifecycleStatus.ACTIVE), eq(MandatoryChargePaymentStatus.UNPAID),
        eq(TODAY), any(), anyInt(), anyLong())).thenReturn(List.of());

    service().list(MONTH, "SERVICE_FEE", "ACTIVE", "UNPAID", PageRequest.of(0, 20));

    var sort = org.mockito.ArgumentCaptor.forClass(Sort.class);
    verify(repository).findAll(eq(MONTH), eq(FeeCode.SERVICE_FEE),
        eq(MandatoryChargeLifecycleStatus.ACTIVE), eq(MandatoryChargePaymentStatus.UNPAID),
        eq(TODAY), sort.capture(), anyInt(), anyLong());
    assertThat(sort.getValue().getOrderFor("billingMonth").isDescending()).isTrue();

    assertThrows(FeeException.class,
        () -> service().list(LocalDate.of(2027, 1, 2), null, null, null,
            PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service().list(null, "PARKING_FEE", null, null, PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service().list(null, null, "OPEN", null, PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service().list(null, null, null, "OPEN", PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service().list(null, null, null, null, PageRequest.of(0, 20, Sort.by("owner"))));
    assertThrows(FeeException.class,
        () -> service().list(null, null, null, null, PageRequest.of(0, 101)));
  }

  @Test
  void getRejectsAMissingCharge() {
    when(repository.findById(any(), eq(TODAY))).thenReturn(Optional.empty());
    FeeException ex = assertThrows(FeeException.class, () -> service().get(UUID.randomUUID()));
    assertThat(ex.status()).isEqualTo(HttpStatus.NOT_FOUND);
  }
}
