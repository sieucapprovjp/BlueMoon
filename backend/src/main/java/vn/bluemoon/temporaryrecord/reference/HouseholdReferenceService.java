package vn.bluemoon.temporaryrecord.reference;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;


/**
 * D-lane integration boundary: read-only reference checks; locks remain held by the caller's write transaction.
 * Replace with the owning lane's service once it exists on main.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class HouseholdReferenceService {
  private final HouseholdReferenceRepository repository;

  public HouseholdReferenceService(HouseholdReferenceRepository repository) { this.repository = repository; }

  public boolean lockExistingHousehold(UUID id) { return repository.lockHousehold(id); }

  /** B3 integration boundary. Serializes occupancy assignment with household closure. */
  public java.util.Optional<Boolean> lockHouseholdForOccupancy(UUID id) {
    return repository.lockHouseholdForOccupancy(id);
  }

  public boolean lockCurrentMembership(UUID householdId, UUID personId, LocalDate date) {
    return repository.lockCurrentMembership(householdId, personId, date);
  }

  public boolean hasTemporaryRecordCovering(UUID householdId, UUID personId, LocalDate endDate) {
    return repository.hasTemporaryRecordCovering(householdId, personId, endDate);
  }
}
