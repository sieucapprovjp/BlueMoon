package vn.bluemoon.fee.parking.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.parking.PlateNumbers;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.VehicleDeregisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleListResponse;
import vn.bluemoon.fee.parking.dto.VehicleRegisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleRegistrationResponse;
import vn.bluemoon.fee.parking.dto.VehicleResponse;
import vn.bluemoon.fee.parking.dto.VehicleUpdateRequest;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository.Coverage;
import vn.bluemoon.fee.parking.repository.VehicleRepository;
import vn.bluemoon.fee.parking.repository.VehicleRepository.VehicleFilter;
import vn.bluemoon.fee.parking.repository.VehicleRepository.VehicleRow;

/** FR-V2-001/005: vehicles and their household registrations (ADR-016). */
@Service
public class VehicleService {
  private static final Logger LOG = LoggerFactory.getLogger(VehicleService.class);
  private static final Set<String> SORT_FIELDS = Set.of("plateNumber", "vehicleType", "createdAt");

  private final VehicleRepository vehicles;
  private final ParkingReferenceRepository reference;
  private final Clock clock;

  @Autowired
  public VehicleService(VehicleRepository vehicles, ParkingReferenceRepository reference) {
    this(vehicles, reference, Clock.systemUTC());
  }

  VehicleService(VehicleRepository vehicles, ParkingReferenceRepository reference, Clock clock) {
    this.vehicles = vehicles;
    this.reference = reference;
    this.clock = clock;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public VehicleListResponse list(UUID householdId, UUID apartmentId, String vehicleType,
      LocalDate activeOn, Pageable pageable) {
    VehicleType type = FeeListRules.parseOptional(VehicleType.class, "vehicleType", vehicleType);
    Sort sort = FeeListRules.safeSort(pageable, SORT_FIELDS, Sort.by(Sort.Order.desc("createdAt")));
    VehicleFilter filter = new VehicleFilter(householdId, apartmentId, type, activeOn);
    long total = vehicles.count(filter);
    List<VehicleRow> rows = vehicles.findAll(filter, sort, pageable.getPageSize(), pageable.getOffset());
    Map<UUID, List<VehicleRegistrationResponse>> registrations = vehicles.registrations(
        rows.stream().map(VehicleRow::id).toList(), FeeListRules.businessDate(clock));
    List<VehicleResponse> items = rows.stream().map(row -> toResponse(row, registrations)).toList();
    return new VehicleListResponse(items, pageable.getPageNumber(), pageable.getPageSize(), total,
        FeeListRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public VehicleResponse get(UUID id) {
    return load(vehicles.findById(id).orElseThrow(this::notFound));
  }

  @Transactional
  public VehicleResponse register(VehicleRegisterRequest request) {
    UUID actor = FeeListRules.requireActor();
    String plate = PlateNumbers.require("plateNumber", request.getPlateNumber());
    VehicleType type = FeeListRules.parseRequired(VehicleType.class, "vehicleType", request.getVehicleType());
    LocalDate start = request.getStartDate();
    if (!reference.householdExists(request.getHouseholdId())) {
      throw FeeException.notFound("No household exists for this id.");
    }
    Coverage coverage = reference.occupancyCovering(request.getHouseholdId(), start)
        .orElseThrow(() -> FeeException.unprocessable("OCCUPANCY_COVERAGE_REQUIRED", "startDate",
            "The household occupies no apartment on the start date."));
    // The registration is fully covered by that occupancy, so it ends when the occupancy does.
    LocalDate end = coverage.end();
    vehicles.lockPlate(plate);
    if (vehicles.plateOverlaps(plate, start, end, null)) throw alreadyRegistered();
    UUID vehicleId;
    try {
      vehicleId = vehicles.insertVehicle(plate, type, end == null, actor);
      vehicles.insertRegistration(vehicleId, request.getHouseholdId(), coverage.apartmentId(), start, end,
          actor);
    } catch (DataIntegrityViolationException ex) {
      throw alreadyRegistered();
    }
    LOG.info("Vehicle {} registered for household {} from {}.", vehicleId, request.getHouseholdId(), start);
    return load(vehicles.findById(vehicleId).orElseThrow(this::notFound));
  }

  @Transactional
  public VehicleResponse update(UUID id, VehicleUpdateRequest request) {
    UUID actor = FeeListRules.requireActor();
    if (request.getPlateNumber() == null && request.getVehicleType() == null) {
      throw FeeException.validation("plateNumber", "At least one field must be supplied.");
    }
    VehicleRow current = vehicles.lockById(id).orElseThrow(this::notFound);
    var registration = vehicles.lockLatestRegistration(id).orElseThrow(this::notFound);
    if (!registration.open()) throw notActive();
    String plate = request.getPlateNumber() == null ? current.plateNumber()
        : PlateNumbers.require("plateNumber", request.getPlateNumber());
    VehicleType type = request.getVehicleType() == null ? current.vehicleType()
        : FeeListRules.parseRequired(VehicleType.class, "vehicleType", request.getVehicleType());
    if (!plate.equals(current.plateNumber())) {
      vehicles.lockPlate(plate);
      if (vehicles.plateOverlaps(plate, registration.startDate(), null, id)) throw alreadyRegistered();
    }
    try {
      vehicles.updateVehicle(id, plate, type, actor);
    } catch (DataIntegrityViolationException ex) {
      throw alreadyRegistered();
    }
    return load(vehicles.findById(id).orElseThrow(this::notFound));
  }

  @Transactional
  public VehicleResponse deregister(UUID id, VehicleDeregisterRequest request) {
    UUID actor = FeeListRules.requireActor();
    vehicles.lockById(id).orElseThrow(this::notFound);
    var registration = vehicles.lockLatestRegistration(id).orElseThrow(this::notFound);
    if (!registration.open()) {
      throw FeeException.conflict("VEHICLE_NOT_ACTIVE", "The vehicle has no open registration.");
    }
    if (!request.getEffectiveTo().isAfter(registration.startDate())) {
      throw FeeException.validation("effectiveTo", "effectiveTo must be after the registration start date.");
    }
    vehicles.endRegistration(id, registration.id(), request.getEffectiveTo(), actor);
    LOG.info("Vehicle {} registration ended on {}.", id, request.getEffectiveTo());
    return load(vehicles.findById(id).orElseThrow(this::notFound));
  }

  private VehicleResponse load(VehicleRow row) {
    return toResponse(row, vehicles.registrations(List.of(row.id()), FeeListRules.businessDate(clock)));
  }

  private VehicleResponse toResponse(VehicleRow row, Map<UUID, List<VehicleRegistrationResponse>> registrations) {
    return new VehicleResponse(row.id(), row.plateNumber(), row.vehicleType(),
        registrations.getOrDefault(row.id(), List.of()), row.createdAt(), row.updatedAt());
  }

  private FeeException alreadyRegistered() {
    return FeeException.conflict("VEHICLE_ALREADY_REGISTERED", "plateNumber",
        "The plate already has a registration that overlaps this period.");
  }

  private FeeException notActive() {
    return FeeException.conflict("VEHICLE_NOT_ACTIVE", "The vehicle has no open registration.");
  }

  private FeeException notFound() {
    return FeeException.notFound("No vehicle exists for this id.");
  }
}
