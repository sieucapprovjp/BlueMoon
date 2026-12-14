package vn.bluemoon.fee.parking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.VehicleDeregisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleRegisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleResponse;
import vn.bluemoon.fee.parking.dto.VehicleUpdateRequest;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.Coverage;
import vn.bluemoon.fee.parking.repository.VehicleRepository;
import vn.bluemoon.fee.parking.repository.VehicleRepository.LatestRegistration;
import vn.bluemoon.fee.parking.repository.VehicleRepository.VehicleRow;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {
  private static final Instant NOW = Instant.parse("2027-03-10T03:00:00Z");
  private static final LocalDate TODAY = LocalDate.of(2027, 3, 10);
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID HOUSEHOLD = UUID.randomUUID();
  private static final UUID APARTMENT = UUID.randomUUID();
  private static final UUID VEHICLE = UUID.randomUUID();
  private static final UUID REGISTRATION = UUID.randomUUID();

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

  private VehicleRow row() {
    return new VehicleRow(VEHICLE, "59A112345", VehicleType.MOTORCYCLE, Instant.EPOCH, Instant.EPOCH);
  }

  private void vehicleLoads() {
    when(vehicles.findById(VEHICLE)).thenReturn(Optional.of(row()));
    when(vehicles.registrations(List.of(VEHICLE), TODAY)).thenReturn(Map.of());
  }

  @Test
  void registersANewVehicleWithANormalizedPlateAndTheCoveringApartment() {
    LocalDate start = TODAY.minusDays(3);
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
    when(reference.occupancyCovering(HOUSEHOLD, start)).thenReturn(Optional.of(new Coverage(APARTMENT, null)));
    when(vehicles.plateOverlaps("59A112345", start, null, null)).thenReturn(false);
    when(vehicles.insertVehicle("59A112345", VehicleType.MOTORCYCLE, true, ACTOR)).thenReturn(VEHICLE);
    vehicleLoads();

    VehicleResponse response = service().register(request("59a1 12345", "MOTORCYCLE", start));

    assertThat(response.id()).isEqualTo(VEHICLE);
    verify(vehicles).lockPlate("59A112345");
    verify(vehicles).insertRegistration(VEHICLE, HOUSEHOLD, APARTMENT, start, null, ACTOR);
  }

  @Test
  void aRegistrationEndsWhenTheCoveringOccupancyEnds() {
    LocalDate end = TODAY.plusDays(20);
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
    when(reference.occupancyCovering(HOUSEHOLD, TODAY)).thenReturn(Optional.of(new Coverage(APARTMENT, end)));
    when(vehicles.insertVehicle("59A112345", VehicleType.MOTORCYCLE, false, ACTOR)).thenReturn(VEHICLE);
    vehicleLoads();

    service().register(request("59A112345", "MOTORCYCLE", TODAY));

    verify(vehicles).insertRegistration(VEHICLE, HOUSEHOLD, APARTMENT, TODAY, end, ACTOR);
  }

  @Test
  void rejectsAnUnknownHouseholdAndAMissingOccupancy() {
    when(reference.householdExists(HOUSEHOLD)).thenReturn(false);
    FeeException unknown = thrown(() -> service().register(request("59A112345", "MOTORCYCLE", TODAY)));
    assertThat(unknown.status()).isEqualTo(HttpStatus.NOT_FOUND);

    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
    when(reference.occupancyCovering(HOUSEHOLD, TODAY)).thenReturn(Optional.empty());
    FeeException uncovered = thrown(() -> service().register(request("59A112345", "MOTORCYCLE", TODAY)));
    assertThat(uncovered.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(uncovered.code()).isEqualTo("OCCUPANCY_COVERAGE_REQUIRED");
    verify(vehicles, never()).insertVehicle(any(), any(), anyBoolean(), any());
  }

  @Test
  void anOverlappingPlateIsAConflict() {
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
    when(reference.occupancyCovering(HOUSEHOLD, TODAY)).thenReturn(Optional.of(new Coverage(APARTMENT, null)));
    when(vehicles.plateOverlaps("59A112345", TODAY, null, null)).thenReturn(true);

    FeeException overlap = thrown(() -> service().register(request("59A112345", "MOTORCYCLE", TODAY)));

    assertThat(overlap.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(overlap.code()).isEqualTo("VEHICLE_ALREADY_REGISTERED");
    verify(vehicles, never()).insertVehicle(any(), any(), anyBoolean(), any());
  }

  @Test
  void aRaceLostToTheDatabaseConstraintIsAConflictToo() {
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
    when(reference.occupancyCovering(HOUSEHOLD, TODAY)).thenReturn(Optional.of(new Coverage(APARTMENT, null)));
    org.mockito.Mockito.doThrow(new DuplicateKeyException("uq_vehicle_registered_plate")).when(vehicles)
        .insertVehicle("59A112345", VehicleType.MOTORCYCLE, true, ACTOR);

    FeeException overlap = thrown(() -> service().register(request("59A112345", "MOTORCYCLE", TODAY)));

    assertThat(overlap.code()).isEqualTo("VEHICLE_ALREADY_REGISTERED");
  }

  @Test
  void writesNeedASignedInAccount() {
    SecurityContextHolder.clearContext();
    FeeException anonymous = thrown(() -> service().register(request("59A112345", "MOTORCYCLE", TODAY)));
    assertThat(anonymous.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void updatesAnOpenVehicleAndChecksPlateCollisions() {
    when(vehicles.lockById(VEHICLE)).thenReturn(Optional.of(row()));
    when(vehicles.lockLatestRegistration(VEHICLE)).thenReturn(Optional.of(
        new LatestRegistration(REGISTRATION, TODAY.minusDays(30), null, true)));
    when(vehicles.plateOverlaps("30F12345", TODAY.minusDays(30), null, VEHICLE)).thenReturn(false);
    vehicleLoads();
    VehicleUpdateRequest request = new VehicleUpdateRequest();
    request.setPlateNumber("30f 12345");
    request.setVehicleType("CAR");

    service().update(VEHICLE, request);

    verify(vehicles).updateVehicle(VEHICLE, "30F12345", VehicleType.CAR, ACTOR);

    when(vehicles.plateOverlaps("30F12345", TODAY.minusDays(30), null, VEHICLE)).thenReturn(true);
    FeeException collision = thrown(() -> service().update(VEHICLE, request));
    assertThat(collision.code()).isEqualTo("VEHICLE_ALREADY_REGISTERED");
  }

  @Test
  void anEndedVehicleCannotBeUpdatedOrDeregisteredAgain() {
    when(vehicles.lockById(VEHICLE)).thenReturn(Optional.of(row()));
    when(vehicles.lockLatestRegistration(VEHICLE)).thenReturn(Optional.of(
        new LatestRegistration(REGISTRATION, TODAY.minusDays(30), TODAY.minusDays(1), false)));
    VehicleUpdateRequest update = new VehicleUpdateRequest();
    update.setVehicleType("CAR");
    VehicleDeregisterRequest deregister = new VehicleDeregisterRequest();
    deregister.setEffectiveTo(TODAY);

    assertThat(thrown(() -> service().update(VEHICLE, update)).code()).isEqualTo("VEHICLE_NOT_ACTIVE");
    assertThat(thrown(() -> service().deregister(VEHICLE, deregister)).code()).isEqualTo("VEHICLE_NOT_ACTIVE");
    verify(vehicles, never()).endRegistration(any(), any(), any(), any());
  }

  @Test
  void anEmptyUpdateIsRejected() {
    FeeException empty = thrown(() -> service().update(VEHICLE, new VehicleUpdateRequest()));
    assertThat(empty.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void deregistersAnOpenRegistrationAfterItsStart() {
    when(vehicles.lockById(VEHICLE)).thenReturn(Optional.of(row()));
    when(vehicles.lockLatestRegistration(VEHICLE)).thenReturn(Optional.of(
        new LatestRegistration(REGISTRATION, TODAY.minusDays(30), null, true)));
    vehicleLoads();
    VehicleDeregisterRequest request = new VehicleDeregisterRequest();

    request.setEffectiveTo(TODAY.minusDays(30));
    assertThat(thrown(() -> service().deregister(VEHICLE, request)).status())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    request.setEffectiveTo(TODAY);
    service().deregister(VEHICLE, request);
    verify(vehicles).endRegistration(VEHICLE, REGISTRATION, TODAY, ACTOR);
  }

  @Test
  void anUnknownVehicleIsNotFound() {
    when(vehicles.findById(VEHICLE)).thenReturn(Optional.empty());
    assertThat(thrown(() -> service().get(VEHICLE)).status()).isEqualTo(HttpStatus.NOT_FOUND);
  }
}
