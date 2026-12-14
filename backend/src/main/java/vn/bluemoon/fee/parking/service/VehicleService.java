package vn.bluemoon.fee.parking.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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
import vn.bluemoon.fee.parking.VehicleStatus;
import vn.bluemoon.fee.parking.VehicleType;
import vn.bluemoon.fee.parking.dto.VehicleDeregisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleDetailResponse;
import vn.bluemoon.fee.parking.dto.VehicleListResponse;
import vn.bluemoon.fee.parking.dto.VehicleRegisterRequest;
import vn.bluemoon.fee.parking.dto.VehicleResponse;
import vn.bluemoon.fee.parking.dto.VehicleUpdateRequest;
import vn.bluemoon.fee.parking.repository.ParkingReferenceRepository;
import vn.bluemoon.fee.parking.repository.VehicleRepository;
import vn.bluemoon.fee.parking.repository.VehicleRepository.VehicleFilter;
import vn.bluemoon.fee.parking.repository.VehicleRepository.VehicleRow;

/** FR-V2-001/005: vehicles and their household registrations (ADR-016, ADR-020). */
@Service
public class VehicleService {
  private static final Logger LOG = LoggerFactory.getLogger(VehicleService.class);
  private static final Set<String> SORT_FIELDS = Set.of("plateNumber", "vehicleType", "startDate", "createdAt");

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
      String status, LocalDate activeOn, String plate, Pageable pageable) {
    VehicleType type = FeeListRules.parseOptional(VehicleType.class, "vehicleType", vehicleType);
    VehicleStatus parsedStatus = FeeListRules.parseOptional(VehicleStatus.class, "status", status);
    String normalizedPlate = null;
    if (plate != null && !plate.isBlank()) {
      normalizedPlate = PlateNumbers.normalize(plate);
      if (normalizedPlate.isEmpty()) {
        throw FeeException.validation("plate", "The plate filter has no letters or digits.");
      }
    }
    Sort sort = FeeListRules.safeSort(pageable, SORT_FIELDS, Sort.by(Sort.Order.desc("startDate")));
    LocalDate today = FeeListRules.businessDate(clock);
    VehicleFilter filter = new VehicleFilter(householdId, apartmentId, type, parsedStatus, activeOn,
        normalizedPlate);
    long total = vehicles.count(filter, today);
    List<VehicleResponse> items = vehicles.findAll(filter, today, sort, pageable.getPageSize(),
        pageable.getOffset());
    return new VehicleListResponse(items, pageable.getPageNumber(), pageable.getPageSize(), total,
        FeeListRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public VehicleDetailResponse get(UUID id) {
    LocalDate today = FeeListRules.businessDate(clock);
    VehicleResponse vehicle = vehicles.findById(id, today).orElseThrow(this::notFound);
    return VehicleDetailResponse.of(vehicle, vehicles.registrations(id, today));
  }

  @Transactional
  public VehicleResponse register(VehicleRegisterRequest request) {
    UUID actor = FeeListRules.requireActor();
    String plate = PlateNumbers.require("plateNumber", request.getPlateNumber());
    VehicleType type = FeeListRules.parseRequired(VehicleType.class, "vehicleType",
        request.getVehicleType());
    String description = FeeListRules.optionalText("description", request.getDescription());
    LocalDate start = request.getStartDate();
    if (start.isAfter(FeeListRules.businessDate(clock))) {
      throw FeeException.validation("startDate", "startDate must not be in the future.");
    }
    Optional<Boolean> open = reference.householdOpen(request.getHouseholdId());
    if (open.isEmpty()) {
      throw FeeException.validation("householdId", "No household exists for this id.");
    }
    if (!open.get()) {
      throw FeeException.validation("householdId", "The household is closed.");
    }
    if (!reference.occupiesOn(request.getHouseholdId(), start)) {
      throw FeeException.validation("startDate",
          "The household occupies no apartment on the start date.");
    }

    UUID vehicleId;
    Optional<VehicleRow> existing = vehicles.findByPlateForUpdate(plate);
    if (existing.isPresent()) {
      if (existing.get().vehicleType() != type) {
        throw FeeException.conflict("VEHICLE_TYPE_MISMATCH", "vehicleType",
            "The plate belongs to a vehicle of type " + existing.get().vehicleType()
                + "; correct the vehicle first.");
      }
      vehicleId = existing.get().id();
    } else {
      try {
        vehicleId = vehicles.insertVehicle(plate, type, description, actor);
      } catch (DataIntegrityViolationException ex) {
        throw alreadyRegistered();
      }
    }
    try {
      vehicles.insertRegistration(vehicleId, request.getHouseholdId(), start, actor);
    } catch (DataIntegrityViolationException ex) {
      throw alreadyRegistered();
    }
    LOG.info("Vehicle {} registered for household {} from {}.", vehicleId, request.getHouseholdId(), start);
    return vehicles.findById(vehicleId, FeeListRules.businessDate(clock)).orElseThrow(this::notFound);
  }

  @Transactional
  public VehicleResponse update(UUID id, VehicleUpdateRequest request) {
    UUID actor = FeeListRules.requireActor();
    if (request.getPlateNumber() == null && request.getVehicleType() == null
        && request.getDescription() == null) {
      throw FeeException.validation("plateNumber", "At least one field must be supplied.");
    }
    VehicleRow current = vehicles.lockById(id).orElseThrow(this::notFound);
    String plate = request.getPlateNumber() == null ? current.plateNumber()
        : PlateNumbers.require("plateNumber", request.getPlateNumber());
    VehicleType type = request.getVehicleType() == null ? current.vehicleType()
        : FeeListRules.parseRequired(VehicleType.class, "vehicleType", request.getVehicleType());
    String description = FeeListRules.optionalText("description", request.getDescription());
    if (!plate.equals(current.plateNumber()) && vehicles.plateUsedByOther(plate, id)) {
      throw alreadyRegistered();
    }
    if (type != current.vehicleType() && vehicles.hasParkingCharges(id)) {
      throw FeeException.conflict("VEHICLE_TYPE_LOCKED", "vehicleType",
          "A parking charge already references this vehicle, so its type cannot change.");
    }
    VehicleResponse before = vehicles.findById(id, FeeListRules.businessDate(clock)).orElseThrow(this::notFound);
    try {
      vehicles.updateVehicle(id, plate, type, description != null ? description : before.description(), actor);
    } catch (DataIntegrityViolationException ex) {
      throw alreadyRegistered();
    }
    return vehicles.findById(id, FeeListRules.businessDate(clock)).orElseThrow(this::notFound);
  }

  @Transactional
  public VehicleResponse deregister(UUID id, VehicleDeregisterRequest request) {
    UUID actor = FeeListRules.requireActor();
    vehicles.lockById(id).orElseThrow(this::notFound);
    var registration = vehicles.lockLatestRegistration(id).orElseThrow(this::notFound);
    if (!registration.open()) {
      throw FeeException.conflict("VEHICLE_REGISTRATION_ENDED",
          "The vehicle has no open registration.");
    }
    if (!request.getEndDate().isAfter(registration.startDate())) {
      throw FeeException.validation("endDate", "endDate must be after the registration start date.");
    }
    vehicles.endRegistration(registration.id(), request.getEndDate(), actor);
    LOG.info("Vehicle {} registration ended on {}.", id, request.getEndDate());
    return vehicles.findById(id, FeeListRules.businessDate(clock)).orElseThrow(this::notFound);
  }

  private FeeException alreadyRegistered() {
    return FeeException.conflict("VEHICLE_ALREADY_REGISTERED", "plateNumber",
        "The plate already has a registration that overlaps this period.");
  }

  private FeeException notFound() {
    return FeeException.notFound("No vehicle exists for this id.");
  }
}
