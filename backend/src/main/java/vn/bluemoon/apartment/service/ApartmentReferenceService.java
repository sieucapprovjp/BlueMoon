package vn.bluemoon.apartment.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.apartment.repository.ApartmentReferenceRepository;

/** Read-only reference checks; locks remain held by the caller's write transaction. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ApartmentReferenceService {
  private final ApartmentReferenceRepository repository;

  public ApartmentReferenceService(ApartmentReferenceRepository repository) { this.repository = repository; }

  public boolean lockExistingApartment(UUID id) { return repository.lockApartment(id); }
}
