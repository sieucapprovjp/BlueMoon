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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.parking.VehicleStatus;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.VehicleDeregisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleRegisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleResponse;
import vn.bluemoon.fee.parking.dto.VehicleUpdateRequest;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.VehicleRepository;
import vn.bluemoon.fee.parking.repository.VehicleRepository.OpenRegistration;
import vn.bluemoon.fee.parking.repository.VehicleRepository.VehicleRow;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {
  private static final Instant NOW = Instant.parse("2027-03-10T03:00:00Z");
  private static final LocalDate TODAY = LocalDate.of(2027, 3, 10);
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID HOUSEHOLD = UUID.randomUUID();
  private static final UUID VEHICLE = UUID.randomUUID();

  @Mock VehicleRepository vehicles;
  @Mock ParkingReferenceRepository reference;

  private VehicleService service() {
    return new VehicleService(vehicles, reference, Clock.fixed(NOW, ZoneOffset.UTC));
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

  private VehicleRegisterRequest request(String plate, String type, LocalDate start) {
    VehicleRegisterRequest request = new VehicleRegisterRequest();
    request.setPlateNumber(plate);
    request.setVehicleType(type);
    request.setHouseholdId(HOUSEHOLD);
    request.setStartDate(start);
    return request;
  }

  private FeeException thrown(Runnable action) {
    return assertThrows(FeeException.class, action::run);
  }

  private VehicleResponse stored() {
    return new VehicleResponse(VEHICLE, "59A112345", VehicleType.MOTORCYCLE, null, VehicleStatus.ACTIVE,
        null, Instant.EPOCH, Instant.EPOCH);
  }

  @Test
  void registersANewVehicleWithANormalizedPlate() {
    when(reference.householdOpen(HOUSEHOLD)).thenReturn(Optional.of(true));
    when(reference.occupiesOn(HOUSEHOLD, TODAY.minusDays(3))).thenReturn(true);
    when(vehicles.findByPlateForUpdate("59A112345")).thenReturn(Optional.empty());
    when(vehicles.insertVehicle("59A112345", VehicleType.MOTORCYCLE, null, ACTOR)).thenReturn(VEHICLE);
    when(vehicles.findById(VEHICLE, TODAY)).thenReturn(Optional.of(stored()));

    VehicleResponse response = service().register(request("59-a1 123.45", "MOTORCYCLE", TODAY.minusDays(3)));

    assertThat(response.id()).isEqualTo(VEHICLE);
    verify(vehicles).insertRegistration(VEHICLE, HOUSEHOLD, TODAY.minusDays(3), ACTOR);
  }

  @Test
  void reusesAnExistingVehicleOfTheSameTypeAndRejectsADifferentType() {
    when(reference.householdOpen(HOUSEHOLD)).thenReturn(Optional.of(true));
    when(reference.occupiesOn(any(), any())).thenReturn(true);
    when(vehicles.findByPlateForUpdate("59A112345"))
        .thenReturn(Optional.of(new VehicleRow(VEHICLE, "59A112345", VehicleType.MOTORCYCLE)));
    when(vehicles.findById(VEHICLE, TODAY)).thenReturn(Optional.of(stored()));

    service().register(request("59A112345", "MOTORCYCLE", TODAY));
    verify(vehicles, never()).insertVehicle(any(), any(), any(), any());
    verify(vehicles).insertRegistration(VEHICLE, HOUSEHOLD, TODAY, ACTOR);

    FeeException mismatch = thrown(() -> service().register(request("59A112345", "CAR", TODAY)));
    assertThat(mismatch.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(mismatch.code()).isEqualTo("VEHICLE_TYPE_MISMATCH");
  }

  @Test
  void mapsAnOverlappingRegistrationToAConflict() {
    when(reference.householdOpen(HOUSEHOLD)).thenReturn(Optional.of(true));
    when(reference.occupiesOn(any(), any())).thenReturn(true);
    when(vehicles.findByPlateForUpdate("59A112345"))
        .thenReturn(Optional.of(new VehicleRow(VEHICLE, "59A112345", VehicleType.MOTORCYCLE)));
    org.mockito.Mockito.doThrow(new DuplicateKeyException("overlap")).when(vehicles)
        .insertRegistration(VEHICLE, HOUSEHOLD, TODAY, ACTOR);

    FeeException overlap = thrown(() -> service().register(request("59A112345", "MOTORCYCLE", TODAY)));

    assertThat(overlap.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(overlap.code()).isEqualTo("VEHICLE_ALREADY_REGISTERED");
  }

  @Test
  void rejectsInvalidRegistrationsBeforeTouchingTheDatabase() {
    FeeException badPlate = thrown(() -> service().register(request("--", "CAR", TODAY)));
    assertThat(badPlate.field()).isEqualTo("plateNumber");
    assertThat(thrown(() -> service().register(request("59A112345", "BUS", TODAY))).field())
        .isEqualTo("vehicleType");
    FeeException future = thrown(() -> service().register(request("59A112345", "CAR", TODAY.plusDays(1))));
    assertThat(future.field()).isEqualTo("startDate");
    verify(vehicles, never()).findByPlateForUpdate(any());
    verify(vehicles, never()).insertRegistration(any(), any(), any(), any());
  }

  @Test
  void rejectsUnknownClosedAndUnoccupiedHouseholds() {
    when(reference.householdOpen(HOUSEHOLD)).thenReturn(Optional.empty());
    assertThat(thrown(() -> service().register(request("59A112345", "CAR", TODAY))).field())
        .isEqualTo("householdId");

    when(reference.householdOpen(HOUSEHOLD)).thenReturn(Optional.of(false));
    assertThat(thrown(() -> service().register(request("59A112345", "CAR", TODAY))).field())
        .isEqualTo("householdId");

    when(reference.householdOpen(HOUSEHOLD)).thenReturn(Optional.of(true));
    when(reference.occupiesOn(HOUSEHOLD, TODAY)).thenReturn(false);
    FeeException unoccupied = thrown(() -> service().register(request("59A112345", "CAR", TODAY)));
    assertThat(unoccupied.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(unoccupied.field()).isEqualTo("startDate");
    verify(vehicles, never()).insertRegistration(any(), any(), any(), any());
  }

  @Test
  void refusesToChangeTheTypeOfAVehicleThatHasBeenBilled() {
    when(vehicles.lockById(VEHICLE))
        .thenReturn(Optional.of(new VehicleRow(VEHICLE, "59A112345", VehicleType.MOTORCYCLE)));
    when(vehicles.hasParkingCharges(VEHICLE)).thenReturn(true);
    VehicleUpdateRequest change = new VehicleUpdateRequest();
    change.setVehicleType("CAR");

    FeeException locked = thrown(() -> service().update(VEHICLE, change));

    assertThat(locked.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(locked.code()).isEqualTo("VEHICLE_TYPE_LOCKED");
    verify(vehicles, never()).updateVehicle(any(), any(), any(), any(), any());
  }

  @Test
  void rejectsAnEmptyUpdate() {
    FeeException empty = thrown(() -> service().update(VEHICLE, new VehicleUpdateRequest()));
    assertThat(empty.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void deregistersOnlyAnOpenRegistrationAfterItsStart() {
    when(vehicles.lockById(VEHICLE))
        .thenReturn(Optional.of(new VehicleRow(VEHICLE, "59A112345", VehicleType.MOTORCYCLE)));
    UUID registration = UUID.randomUUID();
    when(vehicles.lockLatestRegistration(VEHICLE))
        .thenReturn(Optional.of(new OpenRegistration(registration, TODAY.minusDays(20), true)));
    when(vehicles.findById(VEHICLE, TODAY)).thenReturn(Optional.of(stored()));
    VehicleDeregisterRequest request = new VehicleDeregisterRequest();

    request.setEndDate(TODAY.minusDays(20));
    assertThat(thrown(() -> service().deregister(VEHICLE, request)).field()).isEqualTo("endDate");
    verify(vehicles, never()).endRegistration(any(), any(), any());

    request.setEndDate(TODAY.minusDays(1));
    service().deregister(VEHICLE, request);
    verify(vehicles).endRegistration(registration, TODAY.minusDays(1), ACTOR);

    when(vehicles.lockLatestRegistration(VEHICLE))
        .thenReturn(Optional.of(new OpenRegistration(registration, TODAY.minusDays(20), false)));
    FeeException ended = thrown(() -> service().deregister(VEHICLE, request));
    assertThat(ended.code()).isEqualTo("VEHICLE_REGISTRATION_ENDED");
  }

  @Test
  void requiresAnAuthenticatedActorForEveryWrite() {
    SecurityContextHolder.clearContext();
    assertThat(thrown(() -> service().register(request("59A112345", "CAR", TODAY))).status())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    VehicleDeregisterRequest request = new VehicleDeregisterRequest();
    request.setEndDate(TODAY);
    assertThat(thrown(() -> service().deregister(VEHICLE, request)).status()).isEqualTo(HttpStatus.UNAUTHORIZED);
    verify(vehicles, never()).lockById(eq(VEHICLE));
  }
}
