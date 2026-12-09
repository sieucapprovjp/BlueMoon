package vn.bluemoon.temporaryrecord.reference;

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
public class PersonReferenceService {
  private final PersonReferenceRepository repository;

  public PersonReferenceService(PersonReferenceRepository repository) { this.repository = repository; }

  public boolean lockExistingPerson(UUID id) { return repository.lockPerson(id); }
}
