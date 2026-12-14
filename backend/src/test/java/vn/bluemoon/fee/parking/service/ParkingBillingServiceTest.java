package vn.bluemoon.fee.parking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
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
import vn.bluemoon.fee.parking.dto.ParkingChargeBatchResponse;
import vn.bluemoon.fee.parking.dto.ParkingChargeConfirmRequest;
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
    return new ParkingBillingService(reference, rates, charges);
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

  private BillableRegistration billable(String plate, VehicleType type, boolean occupied, boolean owned) {
    return new BillableRegistration(UUID.randomUUID(), UUID.randomUUID(), plate, type,
        occupied ? UUID.randomUUID() : null, occupied ? "A-101" : null, owned ? UUID.randomUUID() : null);
  }

  private ParkingChargeConfirmRequest confirmRequest() {
    ParkingChargeConfirmRequest request = new ParkingChargeConfirmRequest();
    request.setMonth(MONTH);
    return request;
  }

  private Cycle cycle() {
    return new Cycle(CYCLE, MONTH, MONTH.plusDays(14));
  }

  private void stubRates() {
    when(rates.effectiveRate(ParkingFeeCode.MOTORCYCLE_PARKING, MONTH))
        .thenReturn(Optional.of(new RateSnapshot(ParkingFeeCode.MOTORCYCLE_PARKING, MOTORCYCLE_RATE, 70_000)));
  }

  @Test
  void previewChargesEachVehicleItsFullRateAndTotalsByFeeCode() {
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true, true),
        billable("59A222222", VehicleType.MOTORCYCLE, true, true)));
    stubRates();

    ParkingChargePreviewResponse preview = service().preview(MONTH);

    assertThat(preview.items()).hasSize(2).allMatch(line -> line.amountDue() == 70_000);
    assertThat(preview.totals()).hasSize(1);
    assertThat(preview.totals().get(0).totalAmount()).isEqualTo(140_000);
    assertThat(preview.totals().get(0).vehicleCount()).isEqualTo(2);
    assertThat(preview.warnings()).isEmpty();
    verify(rates, never()).effectiveRate(ParkingFeeCode.CAR_PARKING, MONTH);
  }

  @Test
  void previewWarnsAboutUnbillableRegistrationsInsteadOfFailing() {
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true, true),
        billable("59A222222", VehicleType.MOTORCYCLE, true, false),
        billable("59A333333", VehicleType.MOTORCYCLE, false, false)));
    stubRates();

    ParkingChargePreviewResponse preview = service().preview(MONTH);

    assertThat(preview.items()).hasSize(1);
    assertThat(preview.warnings()).extracting(ParkingChargePreviewResponse.Warning::code)
        .containsExactly(ParkingChargePreviewResponse.WarningCode.APARTMENT_WITHOUT_OWNER,
            ParkingChargePreviewResponse.WarningCode.HOUSEHOLD_WITHOUT_OCCUPANCY);
  }

  @Test
  void aMissingRateIsReportedOnlyForVehicleTypesThatAreBilled() {
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true, true),
        billable("59A222222", VehicleType.CAR, true, true)));
    stubRates();
    when(rates.effectiveRate(ParkingFeeCode.CAR_PARKING, MONTH)).thenReturn(Optional.empty());

    FeeException missing = assertThrows(FeeException.class, () -> service().preview(MONTH));

    assertThat(missing.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(missing.code()).isEqualTo("PARKING_RATE_MISSING");
    assertThat(missing.details()).hasSize(1);
    assertThat(missing.details().get(0).message()).contains("CAR_PARKING");
  }

  @Test
  void previewRequiresTheFirstDayOfAMonth() {
    FeeException bad = assertThrows(FeeException.class, () -> service().preview(MONTH.plusDays(1)));
    assertThat(bad.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(bad.field()).isEqualTo("month");
  }

  @Test
  void confirmNeedsAnExistingMandatoryCycle() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.empty());

    FeeException missing = assertThrows(FeeException.class, () -> service().confirm(confirmRequest()));

    assertThat(missing.code()).isEqualTo("BILLING_CYCLE_NOT_CONFIRMED");
    verify(charges, never()).insert(any(), any(), any(), any(), any());
  }

  @Test
  void confirmIsIdempotentOnceAnyChargeExists() {
    ParkingChargeBatchResponse existing = new ParkingChargeBatchResponse(CYCLE, MONTH, MONTH.plusDays(14), 3, 210_000);
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle()));
    when(charges.existsForCycle(CYCLE)).thenReturn(true);
    when(charges.summary(cycle())).thenReturn(existing);

    ParkingBillingService.Confirmation result = service().confirm(confirmRequest());

    assertThat(result.created()).isFalse();
    assertThat(result.batch()).isEqualTo(existing);
    verify(charges).lockCycle(CYCLE);
    verify(charges, never()).insert(any(), any(), any(), any(), any());
  }

  @Test
  void confirmCreatesOneChargePerBillableRegistration() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle()));
    when(charges.existsForCycle(CYCLE)).thenReturn(false);
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true, true),
        billable("59A222222", VehicleType.MOTORCYCLE, true, true)));
    stubRates();
    ParkingChargeBatchResponse batch = new ParkingChargeBatchResponse(CYCLE, MONTH, MONTH.plusDays(14), 2, 140_000);
    when(charges.summary(cycle())).thenReturn(batch);

    ParkingBillingService.Confirmation result = service().confirm(confirmRequest());

    assertThat(result.created()).isTrue();
    verify(charges, org.mockito.Mockito.times(2)).insert(any(), any(), any(), any(), any());
  }

  @Test
  void confirmWritesNothingWhenAnyRegistrationIsUnbillable() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle()));
    when(charges.existsForCycle(CYCLE)).thenReturn(false);
    when(reference.billableOn(MONTH)).thenReturn(List.of(
        billable("59A111111", VehicleType.MOTORCYCLE, true, true),
        billable("59A222222", VehicleType.MOTORCYCLE, true, false)));

    FeeException blocked = assertThrows(FeeException.class, () -> service().confirm(confirmRequest()));

    assertThat(blocked.code()).isEqualTo("APARTMENT_WITHOUT_OWNER");
    assertThat(blocked.details()).hasSize(1);
    verify(charges, never()).insert(any(), any(), any(), any(), any());
  }

  @Test
  void confirmTurnsADuplicateGuardIntoAConflict() {
    when(charges.findCycleByMonth(MONTH)).thenReturn(Optional.of(cycle()));
    when(charges.existsForCycle(CYCLE)).thenReturn(false);
    when(reference.billableOn(MONTH)).thenReturn(List.of(billable("59A111111", VehicleType.MOTORCYCLE, true, true)));
    stubRates();
    when(charges.insert(any(), any(), any(), any(), any())).thenThrow(new DuplicateKeyException("dup"));

    FeeException duplicate = assertThrows(FeeException.class, () -> service().confirm(confirmRequest()));

    assertThat(duplicate.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(duplicate.code()).isEqualTo("PARKING_CHARGE_DUPLICATE");
  }

  @Test
  void confirmRequiresAnAuthenticatedActor() {
    SecurityContextHolder.clearContext();
    assertThat(assertThrows(FeeException.class, () -> service().confirm(confirmRequest())).status())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
