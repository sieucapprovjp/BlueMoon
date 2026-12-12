package vn.bluemoon.fee.billing.reference;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Documented E2 boundary: reads and locks stay inside the caller's billing transaction. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ApartmentBillingReferenceService {
  private final ApartmentBillingReferenceRepository repository;

  public ApartmentBillingReferenceService(ApartmentBillingReferenceRepository repository) {
    this.repository = repository;
  }

  public List<BillingSubject> nonRetiredOn(LocalDate date) {
    return repository.nonRetiredOn(date);
  }

  public Optional<BillingSubject> subject(UUID apartmentId, LocalDate date) {
    return repository.subject(apartmentId, date);
  }

  public boolean lockApartment(UUID apartmentId) {
    return repository.lockApartment(apartmentId);
  }
}
