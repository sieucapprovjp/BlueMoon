package vn.bluemoon.household.service;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.household.repository.HouseholdReferenceRepository;

/** Read-only reference checks; locks remain held by the caller's write transaction. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class HouseholdReferenceService {
  private final HouseholdReferenceRepository repository;

  public HouseholdReferenceService(HouseholdReferenceRepository repository) { this.repository = repository; }

  public boolean lockExistingHousehold(UUID id) { return repository.lockHousehold(id); }

  public boolean lockCurrentMembership(UUID householdId, UUID personId, LocalDate date) {
    return repository.lockCurrentMembership(householdId, personId, date);
  }
}
