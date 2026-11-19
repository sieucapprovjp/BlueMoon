package vn.bluemoon.person.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.person.repository.PersonReferenceRepository;

/** Read-only reference checks; locks remain held by the caller's write transaction. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class PersonReferenceService {
  private final PersonReferenceRepository repository;

  public PersonReferenceService(PersonReferenceRepository repository) { this.repository = repository; }

  public boolean lockExistingPerson(UUID id) { return repository.lockPerson(id); }
}
