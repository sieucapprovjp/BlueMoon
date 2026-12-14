package vn.bluemoon.fee.parking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.ParkingChargePreviewResponse;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository;
import vn.bluemoon.fee.parking.repository.ParkingChargeRepository.Cycle;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.BillableRegistration;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository.RateSnapshot;

@ExtendWith(MockitoExtension.class)
class ParkingBillingServiceTest {
  private static final LocalDate MONTH = LocalDate.of(2027, 4, 1);
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID CYCLE = UUID.randomUUID();
  private static final UUID MOTORCYCLE_RATE = UUID.randomUUID();
  private static final UUID CAR_RATE = UUID.randomUUID();

  @Mock ParkingReferenceRepository reference;
  @Mock VehicleFeeRateRepository rates;
  @Mock ParkingChargeRepository charges;

  private ParkingBillingService service() {
    return new ParkingBillingService(reference, rates, charges,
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

  private BillableRegistration billable(String plate, VehicleType type, boolean owned) {
    return new BillableRegistration(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), plate, type,
        UUID.randomUUID(), "A-101", owned ? UUID.randomUUID() : null);
  }

  private Cycle cycle(boolean parkingConfirmed) {
    return new Cycle(CYCLE, MONTH, MONTH.plusDays(14), parkingConfirmed);
  }

  private void stubMotorcycleRate() {
    when(rates.effectiveRate(ParkingFeeCode.MOTORCYCLE_PARKING, MONTH))
        .thenReturn(Optional.of(new RateSnapshot(ParkingFeeCode.MOTORCYCLE_PARKING, MOTORCYCLE_RATE, 70_000)));
  }

  private FeeException thrown(Runnable action) {
    return assertThrows(FeeException.class, action::run);
  }

  @Test
  void previewChargesEachVehicleItsFullRateAndTotalsTheMonth() {
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true),
        billable("59A222222", VehicleType.MOTORCYCLE, true)));
    stubMotorcycleRate();

    ParkingChargePreviewResponse preview = service().preview(MONTH);

    assertThat(preview.billingMonth()).isEqualTo(MONTH);
    assertThat(preview.items()).hasSize(2).allMatch(line -> line.amountDue() == 70_000);
    assertThat(preview.vehicleCount()).isEqualTo(2);
    assertThat(preview.totalAmountDue()).isEqualTo(140_000);
    verify(rates, never()).effectiveRate(ParkingFeeCode.CAR_PARKING, MONTH);
  }

  @Test
  void previewOfAMonthWithoutVehiclesIsEmptyAndNeedsNoRate() {
    when(reference.billableOn(MONTH)).thenReturn(List.of());

    ParkingChargePreviewResponse preview = service().preview(MONTH);

    assertThat(preview.items()).isEmpty();
    assertThat(preview.totalAmountDue()).isZero();
  }

  @Test
  void aMissingRateIsReportedOnlyForVehicleTypesThatAreBilled() {
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true),
        billable("30F11111", VehicleType.CAR, true)));
    stubMotorcycleRate();
    when(rates.effectiveRate(ParkingFeeCode.CAR_PARKING, MONTH)).thenReturn(Optional.empty());

    FeeException missing = thrown(() -> service().preview(MONTH));

    assertThat(missing.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(missing.code()).isEqualTo("VEHICLE_FEE_RATE_MISSING");
    assertThat(missing.details()).hasSize(1);
  }

  @Test
  void anApartmentWithoutAnOwnerIsPreviewedWithAWarningButBlocksConfirmation() {
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true),
        billable("59A222222", VehicleType.MOTORCYCLE, false)));
    stubMotorcycleRate();

    ParkingChargePreviewResponse preview = service().preview(MONTH);
    assertThat(preview.items()).hasSize(2);
    assertThat(preview.vehicleCount()).isEqualTo(2);
    assertThat(preview.items()).filteredOn(row -> row.ownerPersonId() == null).hasSize(1);
    assertThat(preview.warnings()).hasSize(1);
    assertThat(preview.warnings().get(0).code().name()).isEqualTo("APARTMENT_WITHOUT_OWNER");

    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle(false)));
    when(charges.findCycleById(CYCLE)).thenReturn(Optional.of(cycle(false)));
    FeeException confirm = thrown(() -> service().confirm(MONTH));
    assertThat(confirm.code()).isEqualTo("APARTMENT_WITHOUT_OWNER");
    verify(charges, never()).insert(any(), any(), any(), any(), any());
    verify(charges, never()).markParkingConfirmed(any(), any());
  }

  @Test
  void aMonthMustStartOnTheFirstDay() {
    FeeException failure = thrown(() -> service().preview(MONTH.plusDays(1)));
    assertThat(failure.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(failure.field()).isEqualTo("billingMonth");
  }

  @Test
  void confirmationNeedsTheMandatoryCycle() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.empty());

    FeeException failure = thrown(() -> service().confirm(MONTH));

    assertThat(failure.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(failure.code()).isEqualTo("BILLING_CYCLE_MISSING");
  }

  @Test
  void confirmationCreatesChargesAndMarksTheCycle() {
    BillableRegistration first = billable("59A111111", VehicleType.MOTORCYCLE, true);
    BillableRegistration second = billable("59A222222", VehicleType.MOTORCYCLE, true);
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle(false)));
    when(charges.findCycleById(CYCLE)).thenReturn(Optional.of(cycle(false)));
    when(reference.billableOn(MONTH)).thenReturn(List.of(first, second));
    stubMotorcycleRate();
    when(charges.findActiveByCycle(CYCLE, LocalDate.of(2027, 4, 5))).thenReturn(List.of());

    ParkingBillingService.Confirmation confirmation = service().confirm(MONTH);

    assertThat(confirmation.created()).isTrue();
    verify(charges).lockCycle(CYCLE);
    verify(charges).insert(any(), org.mockito.ArgumentMatchers.eq(first), any(), org.mockito.ArgumentMatchers.isNull(),
        org.mockito.ArgumentMatchers.eq(ACTOR));
    verify(charges).insert(any(), org.mockito.ArgumentMatchers.eq(second), any(), org.mockito.ArgumentMatchers.isNull(),
        org.mockito.ArgumentMatchers.eq(ACTOR));
    verify(charges).markParkingConfirmed(CYCLE, ACTOR);
  }

  @Test
  void aMonthWithNoVehiclesStillMarksTheCycleConfirmed() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle(false)));
    when(charges.findCycleById(CYCLE)).thenReturn(Optional.of(cycle(false)));
    when(reference.billableOn(MONTH)).thenReturn(List.of());

    ParkingBillingService.Confirmation confirmation = service().confirm(MONTH);

    assertThat(confirmation.created()).isTrue();
    assertThat(confirmation.body().chargeCount()).isZero();
    verify(charges).markParkingConfirmed(CYCLE, ACTOR);
  }

  @Test
  void aRepeatedConfirmationReturnsTheExistingChargesWithoutCreatingAny() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle(true)));
    when(charges.findCycleById(CYCLE)).thenReturn(Optional.of(cycle(true)));
    when(charges.findActiveByCycle(CYCLE, LocalDate.of(2027, 4, 5))).thenReturn(List.of());

    ParkingBillingService.Confirmation confirmation = service().confirm(MONTH);

    assertThat(confirmation.created()).isFalse();
    verify(reference, never()).billableOn(any());
    verify(charges, never()).insert(any(), any(), any(), any(), any());
    verify(charges, never()).markParkingConfirmed(any(), any());
  }

  @Test
  void aDuplicateGuardFiringIsAConflict() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle(false)));
    when(charges.findCycleById(CYCLE)).thenReturn(Optional.of(cycle(false)));
    when(reference.billableOn(MONTH)).thenReturn(List.of(billable("59A111111", VehicleType.MOTORCYCLE, true)));
    stubMotorcycleRate();
    when(charges.insert(any(), any(), any(), any(), any())).thenThrow(new DuplicateKeyException("uq"));

    FeeException failure = thrown(() -> service().confirm(MONTH));

    assertThat(failure.code()).isEqualTo("PARKING_CHARGE_STATE_CONFLICT");
    verify(charges, never()).markParkingConfirmed(any(), any());
  }

  @Test
  void carRatesAreReadFromTheRateTableNeverHardCoded() {
    when(reference.billableOn(MONTH)).thenReturn(List.of(billable("30F11111", VehicleType.CAR, true)));
    when(rates.effectiveRate(ParkingFeeCode.CAR_PARKING, MONTH))
        .thenReturn(Optional.of(new RateSnapshot(ParkingFeeCode.CAR_PARKING, CAR_RATE, 1_200_000)));

    ParkingChargePreviewResponse preview = service().preview(MONTH);

    assertThat(preview.items().get(0).rateVndPerVehicle()).isEqualTo(1_200_000);
  }
}
