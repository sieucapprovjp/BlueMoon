package vn.bluemoon.temporaryrecord.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.temporaryrecord.reference.ApartmentReferenceService;
import vn.bluemoon.temporaryrecord.reference.HouseholdReferenceService;
import vn.bluemoon.temporaryrecord.reference.PersonReferenceService;
import vn.bluemoon.temporaryrecord.dto.TemporaryAbsenceRegistrationRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryResidenceRegistrationRequest;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordFilter;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordListResponse;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordResponse;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordUpdateRequest;
import vn.bluemoon.temporaryrecord.repository.TemporaryRecordRepository;

@Service
@Transactional
public class TemporaryRecordService {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private final TemporaryRecordRepository repository;
  private final PersonReferenceService people;
  private final HouseholdReferenceService households;
  private final ApartmentReferenceService apartments;
  private final Clock clock;

  @Autowired
  public TemporaryRecordService(TemporaryRecordRepository repository, PersonReferenceService people,
      HouseholdReferenceService households, ApartmentReferenceService apartments) {
    this(repository, people, households, apartments, Clock.systemUTC());
  }

  TemporaryRecordService(TemporaryRecordRepository repository, PersonReferenceService people,
      HouseholdReferenceService households, ApartmentReferenceService apartments, Clock clock) {
    this.repository = repository;
    this.people = people;
    this.households = households;
    this.apartments = apartments;
    this.clock = clock;
  }

  public TemporaryRecordResponse registerAbsence(TemporaryAbsenceRegistrationRequest request) {
    requireEndAfterStart(request.startDate, request.expectedEndDate, "expectedEndDate");
    lockReferences(request.personId, request.householdId);
    if (!households.lockCurrentMembership(request.householdId, request.personId,
        LocalDate.now(clock.withZone(BUILDING_ZONE)))) {
      throw TemporaryRecordException.invalid("personId", "The person must currently belong to the household.");
    }
    return repository.register(TemporaryRecordType.ABSENCE, request.personId, request.householdId, null,
        request.startDate, request.expectedEndDate, request.destination, request.reason);
  }

  public TemporaryRecordResponse registerResidence(TemporaryResidenceRegistrationRequest request) {
    requireEndAfterStart(request.startDate, request.expectedEndDate, "expectedEndDate");
    lockReferences(request.personId, request.householdId);
    if (!apartments.lockExistingApartment(request.apartmentId)) throw TemporaryRecordException.notFound();
    return repository.register(TemporaryRecordType.RESIDENCE, request.personId, request.householdId,
        request.apartmentId, request.startDate, request.expectedEndDate, request.previousLocation, request.reason);
  }

  public TemporaryRecordResponse update(TemporaryRecordType type, UUID id, TemporaryRecordUpdateRequest request) {
    if (request.startDate == null && request.expectedEndDate == null && request.location() == null
        && request.reason == null) {
      throw TemporaryRecordException.invalid(null, "At least one field must be supplied.");
    }
    TemporaryRecordResponse record = repository.lock(type, id);
    requireRegistered(record);
    LocalDate start = request.startDate != null ? request.startDate : record.startDate();
    LocalDate end = request.expectedEndDate != null ? request.expectedEndDate : record.expectedEndDate();
    requireEndAfterStart(start, end, "expectedEndDate");
    String storedLocation = type == TemporaryRecordType.ABSENCE ? record.destination() : record.previousLocation();
    return repository.update(type, id, start, end,
        request.location() != null ? request.location() : storedLocation,
        request.reason != null ? request.reason : record.reason());
  }

  public TemporaryRecordResponse end(TemporaryRecordType type, UUID id, LocalDate actualEndDate) {
    TemporaryRecordResponse record = repository.lock(type, id);
    requireRegistered(record);
    requireEndAfterStart(record.startDate(), actualEndDate, "actualEndDate");
    // V2's generated range, temporal FK and exclusion constraint revalidate the changed period.
    return repository.end(type, id, actualEndDate);
  }

  public TemporaryRecordResponse cancel(TemporaryRecordType type, UUID id) {
    requireRegistered(repository.lock(type, id));
    return repository.cancel(type, id);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public TemporaryRecordListResponse list(TemporaryRecordType type, TemporaryRecordFilter filter) {
    return repository.list(type, filter);
  }

  private void lockReferences(UUID personId, UUID householdId) {
    if (!people.lockExistingPerson(personId) || !households.lockExistingHousehold(householdId)) {
      throw TemporaryRecordException.notFound();
    }
  }

  private void requireRegistered(TemporaryRecordResponse record) {
    if (!"REGISTERED".equals(record.status())) throw TemporaryRecordException.stateConflict();
  }

  private void requireEndAfterStart(LocalDate start, LocalDate end, String field) {
    if (start == null || end == null || !end.isAfter(start)) {
      throw TemporaryRecordException.invalid(field, "The end date must be after the start date.");
    }
  }
}
