package vn.bluemoon.fee.parking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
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
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.ParkingChargeResponse;
import vn.bluemoon.fee.billing.MandatoryChargePaymentStatus;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.Cycle;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.LockedParkingCharge;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.BillableRegistration;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository.RateSnapshot;

@ExtendWith(MockitoExtension.class)
class ParkingChargeServiceTest {
  private static final LocalDate MONTH = LocalDate.of(2027, 4, 1);
  private static final LocalDate TODAY = LocalDate.of(2027, 4, 5);
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID CHARGE = UUID.randomUUID();
  private static final UUID REPLACEMENT = UUID.randomUUID();
  private static final UUID CYCLE = UUID.randomUUID();
  private static final UUID REGISTRATION = UUID.randomUUID();
  private static final Cycle CYCLE_ROW = new Cycle(CYCLE, MONTH, MONTH.plusDays(14), true);

  @Mock ParkingChargeRepository charges;
  @Mock ParkingReferenceRepository reference;
  @Mock VehicleFeeRateRepository rates;

  private ParkingChargeService service() {
    return new ParkingChargeService(charges, reference, rates,
        Clock.fixed(Instant.parse("2027-04-05T03:00:00Z"), ZoneOffset.UTC));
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

  private LockedParkingCharge locked(MandatoryChargeLifecycleStatus status) {
    return new LockedParkingCharge(CHARGE, CYCLE, MONTH, REGISTRATION, ParkingFeeCode.MOTORCYCLE_PARKING, status);
  }

  private BillableRegistration subject(boolean owned) {
    return new BillableRegistration(REGISTRATION, UUID.randomUUID(), UUID.randomUUID(), "59A111111",
        VehicleType.MOTORCYCLE, UUID.randomUUID(), "A-101", owned ? UUID.randomUUID() : null);
  }

  private ParkingChargeResponse response(UUID id) {
    return new ParkingChargeResponse(id, CYCLE, MONTH, MONTH.plusDays(14), UUID.randomUUID(), "A-101",
        UUID.randomUUID(), UUID.randomUUID(), REGISTRATION, "59A111111", VehicleType.MOTORCYCLE,
        UUID.randomUUID(), ParkingFeeCode.MOTORCYCLE_PARKING, 70_000, 70_000,
        MandatoryChargeLifecycleStatus.ACTIVE, MandatoryChargePaymentStatus.UNPAID, 0, 70_000, null, null,
        null, Instant.EPOCH);
  }

  private void stubRecompute() {
    when(charges.findCycleById(CYCLE)).thenReturn(Optional.of(CYCLE_ROW));
    when(reference.billableRegistration(REGISTRATION, MONTH)).thenReturn(Optional.of(subject(true)));
    when(rates.effectiveRate(ParkingFeeCode.MOTORCYCLE_PARKING, MONTH)).thenReturn(Optional.of(
        new RateSnapshot(ParkingFeeCode.MOTORCYCLE_PARKING, UUID.randomUUID(), 80_000)));
    when(charges.insert(eq(CYCLE_ROW), any(), any(), eq(CHARGE), eq(ACTOR))).thenReturn(REPLACEMENT);
    when(charges.findById(REPLACEMENT, TODAY)).thenReturn(Optional.of(response(REPLACEMENT)));
  }

  private FeeException thrown(Runnable action) {
    return assertThrows(FeeException.class, action::run);
  }

  @Test
  void replacingAnActiveChargeVoidsItAndCreatesTheLinkedReplacement() {
    when(charges.lockCharge(CHARGE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.ACTIVE)));
    when(charges.findReplacementId(CHARGE)).thenReturn(Optional.empty());
    when(charges.hasEffectiveAllocation(CHARGE)).thenReturn(false);
    stubRecompute();

    ParkingChargeService.Replacement result = service().replace(CHARGE, " rate corrected ");

    assertThat(result.created()).isTrue();
    assertThat(result.charge().id()).isEqualTo(REPLACEMENT);
    verify(charges).voidCharge(CHARGE, "rate corrected", ACTOR);
  }

  @Test
  void replacingAVoidedChargeWithoutReplacementJustCreatesOne() {
    when(charges.lockCharge(CHARGE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.VOID)));
    when(charges.findReplacementId(CHARGE)).thenReturn(Optional.empty());
    stubRecompute();

    assertThat(service().replace(CHARGE, "missed").created()).isTrue();
    verify(charges, never()).voidCharge(any(), any(), any());
  }

  @Test
  void aRepeatedReplacementReturnsTheExistingOne() {
    when(charges.lockCharge(CHARGE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.VOID)));
    when(charges.findReplacementId(CHARGE)).thenReturn(Optional.of(REPLACEMENT));
    when(charges.findById(REPLACEMENT, TODAY)).thenReturn(Optional.of(response(REPLACEMENT)));

    ParkingChargeService.Replacement result = service().replace(CHARGE, "again");

    assertThat(result.created()).isFalse();
    verify(charges, never()).insert(any(), any(), any(), any(), any());
  }

  @Test
  void anAllocatedChargeCanNeitherBeVoidedNorReplaced() {
    when(charges.lockCharge(CHARGE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.ACTIVE)));
    when(charges.hasEffectiveAllocation(CHARGE)).thenReturn(true);
    when(charges.findReplacementId(CHARGE)).thenReturn(Optional.empty());

    FeeException replace = thrown(() -> service().replace(CHARGE, "x"));
    FeeException voided = thrown(() -> service().voidCharge(CHARGE, "x"));

    assertThat(replace.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(replace.code()).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");
    assertThat(voided.code()).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");
    verify(charges, never()).voidCharge(any(), any(), any());
  }

  @Test
  void aChargeThatCannotBeRecomputedConflicts() {
    when(charges.lockCharge(CHARGE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.VOID)));
    when(charges.findReplacementId(CHARGE)).thenReturn(Optional.empty());
    when(charges.findCycleById(CYCLE)).thenReturn(Optional.of(CYCLE_ROW));

    when(reference.billableRegistration(REGISTRATION, MONTH)).thenReturn(Optional.empty());
    assertThat(thrown(() -> service().replace(CHARGE, "x")).code()).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");

    when(reference.billableRegistration(REGISTRATION, MONTH)).thenReturn(Optional.of(subject(false)));
    assertThat(thrown(() -> service().replace(CHARGE, "x")).code()).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");

    when(reference.billableRegistration(REGISTRATION, MONTH)).thenReturn(Optional.of(subject(true)));
    when(rates.effectiveRate(ParkingFeeCode.MOTORCYCLE_PARKING, MONTH)).thenReturn(Optional.empty());
    assertThat(thrown(() -> service().replace(CHARGE, "x")).code()).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");
  }

  @Test
  void aReasonIsRequiredAndTheChargeMustExist() {
    assertThat(thrown(() -> service().replace(CHARGE, "  ")).status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(thrown(() -> service().voidCharge(CHARGE, null)).status())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    when(charges.lockCharge(CHARGE)).thenReturn(Optional.empty());
    assertThat(thrown(() -> service().replace(CHARGE, "x")).status()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void voidingTwiceIsAConflict() {
    when(charges.lockCharge(CHARGE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.VOID)));

    assertThat(thrown(() -> service().voidCharge(CHARGE, "x")).status()).isEqualTo(HttpStatus.CONFLICT);
  }
}
