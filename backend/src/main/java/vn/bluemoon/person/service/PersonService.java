package vn.bluemoon.person.service;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.person.dto.PersonFilter;
import vn.bluemoon.person.dto.PersonRequest;
import vn.bluemoon.person.entity.Person;
import vn.bluemoon.person.repository.PersonRepository;

@Service
@Transactional
public class PersonService {

  private static final List<String> ALLOWED_SORT_FIELDS = List.of("fullName", "createdAt", "updatedAt");
  private static final int MIN_PAGE_SIZE = 1;
  private static final int MAX_PAGE_SIZE = 100;

  private final PersonRepository personRepository;

  public PersonService(PersonRepository personRepository) {
    this.personRepository = personRepository;
  }

  @Transactional(readOnly = true)
  public Page<Person> listPeople(PersonFilter filter, Pageable pageable) {
    // Validate and build safe sorting with a unique tie-breaker (id)
    Pageable safePageable = createSafePageable(pageable);

    // Build search specification based on filters
    Specification<Person> spec = buildSpecification(filter);

    return personRepository.findAll(spec, safePageable);
  }

  @Transactional(readOnly = true)
  public Person getPersonById(UUID id) {
    return personRepository.findById(id)
        .orElseThrow(() -> new PersonNotFoundException(id));
  }

  public Person createPerson(PersonRequest request) {
    String normalizedNationalId = Person.normalizeNationalId(request.nationalId());

    // Check if national ID already exists (must be unique if provided)
    if (normalizedNationalId != null && personRepository.existsByNationalId(normalizedNationalId)) {
      throw new PersonConflictException("National ID already exists: " + normalizedNationalId);
    }

    Person person = new Person();
    mapRequestToPerson(request, person);

    return personRepository.save(person);
  }

  public Person updatePerson(UUID id, PersonRequest request) {
    Person person = lockPerson(id);
    if (personRepository.hasUnfinishedOwnership(id, businessDate())
        && (Person.normalizeEmail(request.email()) == null
            || Person.normalizeNationalId(request.nationalId()) == null)) {
      throw new PersonInvalidQueryException("An apartment owner must retain email and CCCD.");
    }
    String newNationalId = Person.normalizeNationalId(request.nationalId());

    // Check uniqueness if national ID is changing
    if (newNationalId != null && !newNationalId.equals(person.getNationalId())) {
      if (personRepository.existsByNationalId(newNationalId)) {
        throw new PersonConflictException("National ID already exists: " + newNationalId);
      }
    }

    mapRequestToPerson(request, person);
    return personRepository.save(person);
  }

  public Person archivePerson(UUID id) {
    Person person = lockPerson(id);
    if (personRepository.hasUnfinishedOwnership(id, businessDate())) {
      throw new PersonConflictException("An apartment owner with an unfinished ownership cannot be archived.");
    }
    if (person.getArchivedAt() != null) {
      throw new PersonConflictException("Person is already archived");
    }
    person.archive();
    return personRepository.save(person);
  }

  public Person restorePerson(UUID id) {
    Person person = lockPerson(id);
    if (person.getArchivedAt() == null) {
      throw new PersonConflictException("Person is already active");
    }
    person.restore();
    return personRepository.save(person);
  }

  /** Called inside the apartment transaction. The person lock prevents racing profile changes. */
  public void lockEligibleApartmentOwner(UUID id) {
    Person person = lockPerson(id);
    if (person.getArchivedAt() != null) {
      throw new PersonConflictException("An archived person cannot become an apartment owner.");
    }
    if (person.getEmail() == null || person.getNationalId() == null) {
      throw new PersonInvalidQueryException("An apartment owner must have email and CCCD.");
    }
  }

  private Person lockPerson(UUID id) {
    return personRepository.findLockedById(id)
        .orElseThrow(() -> new PersonNotFoundException(id));
  }

  private LocalDate businessDate() {
    return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
  }

  private void mapRequestToPerson(PersonRequest request, Person person) {
    person.setFullName(request.fullName());
    person.setGender(request.gender());
    person.setPhone(request.phone());
    person.setEmail(request.email());
    person.setNationalId(request.nationalId());
  }

  private Pageable createSafePageable(Pageable pageable) {
    int pageSize = pageable.getPageSize();
    // The contract and docs/architecture/api.md allow 1..100 items per page and reject
    // out-of-range values with 422 instead of echoing an invalid size in PageMetadata.
    if (pageSize < MIN_PAGE_SIZE || pageSize > MAX_PAGE_SIZE) {
      throw new PersonInvalidQueryException(
          "Page size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
    }

    List<Sort.Order> orders = new ArrayList<>();

    if (pageable.getSort().isSorted()) {
      for (Sort.Order order : pageable.getSort()) {
        String property = order.getProperty();
        // Validate sort allowlist, throw PersonInvalidQueryException (mapped to 422) if invalid
        if (!ALLOWED_SORT_FIELDS.contains(property)) {
          throw new PersonInvalidQueryException("Unsupported sort field: " + property);
        }
        orders.add(order);
      }
    } else {
      // Default sort order if none provided
      orders.add(Sort.Order.asc("fullName"));
    }

    // Always add a stable tie-breaker sort by ID
    orders.add(Sort.Order.asc("id"));

    return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
  }

  private Specification<Person> buildSpecification(PersonFilter filter) {
    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      if (filter != null) {
        // Filter by search name (contains query, case-insensitive & diacritics-insensitive)
        if (filter.q() != null && !filter.q().isBlank()) {
          String normalizedQ = SearchNameNormalizer.normalize(filter.q());
          if (normalizedQ.isEmpty()) {
            // Input that normalizes to nothing (e.g. only combining marks) cannot match a name
            // produced by the same normalizer; match nothing instead of acting as a wildcard.
            predicates.add(criteriaBuilder.disjunction());
          } else {
            // Escape LIKE wildcards so user input is matched literally
            String escapedQ = normalizedQ
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
            predicates.add(criteriaBuilder.like(root.get("searchName"), "%" + escapedQ + "%", '\\'));
          }
        }

        // Exact filters
        if (filter.nationalId() != null && !filter.nationalId().isBlank()) {
          predicates.add(criteriaBuilder.equal(root.get("nationalId"), filter.nationalId().trim()));
        }

        if (filter.email() != null && !filter.email().isBlank()) {
          predicates.add(criteriaBuilder.equal(root.get("email"), filter.email().trim().toLowerCase()));
        }

        if (filter.phone() != null && !filter.phone().isBlank()) {
          predicates.add(criteriaBuilder.equal(root.get("phone"), filter.phone().trim()));
        }

        // Status filter: ACTIVE (archivedAt IS NULL) vs ARCHIVED (archivedAt IS NOT NULL)
        if (filter.status() != null) {
          if ("ACTIVE".equalsIgnoreCase(filter.status())) {
            predicates.add(criteriaBuilder.isNull(root.get("archivedAt")));
          } else if ("ARCHIVED".equalsIgnoreCase(filter.status())) {
            predicates.add(criteriaBuilder.isNotNull(root.get("archivedAt")));
          } else {
            throw new PersonInvalidQueryException("Unsupported status filter: " + filter.status());
          }
        }
      }

      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }
}
