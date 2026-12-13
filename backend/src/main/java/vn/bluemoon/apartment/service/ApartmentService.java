package vn.bluemoon.apartment.service;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.apartment.dto.ApartmentFilter;
import vn.bluemoon.apartment.dto.ApartmentInitialOwnerRequest;
import vn.bluemoon.apartment.dto.ApartmentListResponse;
import vn.bluemoon.apartment.dto.ApartmentOccupancyEndRequest;
import vn.bluemoon.apartment.dto.ApartmentOccupancyRequest;
import vn.bluemoon.apartment.dto.ApartmentOccupancyResponse;
import vn.bluemoon.apartment.dto.ApartmentOwnerTransferRequest;
import vn.bluemoon.apartment.dto.ApartmentOwnershipResponse;
import vn.bluemoon.apartment.dto.ApartmentRequest;
import vn.bluemoon.apartment.dto.ApartmentResponse;
import vn.bluemoon.apartment.entity.Apartment;
import vn.bluemoon.apartment.repository.ApartmentRepository;
import vn.bluemoon.apartment.repository.ApartmentRelationshipRepository;
import vn.bluemoon.person.service.PersonService;
import vn.bluemoon.temporaryrecord.reference.HouseholdReferenceService;

@Service
public class ApartmentService {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private final ApartmentRepository repository;
  private final ApartmentRelationshipRepository relationships;
  private final PersonService people;
  private final HouseholdReferenceService households;

  public ApartmentService(ApartmentRepository repository, ApartmentRelationshipRepository relationships,
      PersonService people, HouseholdReferenceService households) {
    this.repository = repository;
    this.relationships = relationships;
    this.people = people;
    this.households = households;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ApartmentListResponse list(ApartmentFilter filter, Pageable pageable) {
    LocalDate date = businessDate();
    List<UUID> matchingIds = null;
    if (filter.ownerId() != null || filter.householdId() != null) {
      matchingIds = relationships.matchingApartmentIds(filter.ownerId(), filter.householdId(), date);
    }
    Page<Apartment> page = repository.findAll(buildSpecification(filter, matchingIds), pageable);
    List<UUID> ids = page.getContent().stream().map(Apartment::getId).toList();
    Map<UUID, ApartmentOwnershipResponse> owners = new HashMap<>();
    relationships.currentOwners(ids, date).forEach(owner -> owners.put(owner.apartmentId(), owner));
    Map<UUID, ApartmentOccupancyResponse> occupancies = new HashMap<>();
    relationships.currentOccupancies(ids, date).forEach(occupancy -> occupancies.put(occupancy.apartmentId(), occupancy));
    return ApartmentListResponse.from(page.map(apartment -> {
      ApartmentOwnershipResponse owner = owners.get(apartment.getId());
      return ApartmentResponse.from(apartment).withRelationships(
          owner == null ? null : new ApartmentResponse.OwnerSummary(owner.ownerId()),
          occupancies.get(apartment.getId()));
    }));
  }

  private static Specification<Apartment> buildSpecification(ApartmentFilter filter, List<UUID> matchingIds) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (filter.code() != null && !filter.code().isBlank()) {
        predicates.add(cb.like(cb.lower(root.get("code")), "%" + filter.code().toLowerCase(java.util.Locale.ROOT) + "%"));
      }
      if (filter.floor() != null) predicates.add(cb.equal(root.get("floor"), filter.floor()));
      if ("ACTIVE".equalsIgnoreCase(filter.status())) predicates.add(cb.isNull(root.get("retiredAt")));
      else if ("RETIRED".equalsIgnoreCase(filter.status())) predicates.add(cb.isNotNull(root.get("retiredAt")));
      if (filter.minArea() != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("areaSquareMeters"), filter.minArea()));
      }
      if (filter.maxArea() != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("areaSquareMeters"), filter.maxArea()));
      }
      if (matchingIds != null) {
        predicates.add(matchingIds.isEmpty() ? cb.disjunction() : root.get("id").in(matchingIds));
      }
      return cb.and(predicates.toArray(new Predicate[0]));
    };
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ApartmentResponse getById(UUID id) {
    return response(findOrThrow(id));
  }

  @Transactional
  public ApartmentResponse create(ApartmentRequest request) {
    String code = Apartment.normalizeCode(request.code());
    if (repository.existsByCode(code)) {
      throw new ApartmentConflictException("An apartment with this code already exists.");
    }
    Apartment apartment = new Apartment(code, request.floor(), request.areaSquareMeters());
    return response(repository.saveAndFlush(apartment));
  }

  @Transactional
  public ApartmentResponse update(UUID id, ApartmentRequest request) {
    Apartment apartment = lockApartment(id);
    String code = Apartment.normalizeCode(request.code());
    if (!code.equals(apartment.getCode()) && repository.existsByCode(code)) {
      throw new ApartmentConflictException("An apartment with this code already exists.");
    }
    apartment.updateDetails(code, request.floor(), request.areaSquareMeters());
    return response(apartment);
  }

  @Transactional
  public ApartmentResponse retire(UUID id) {
    Apartment apartment = lockApartment(id);
    requireActive(apartment);
    if (relationships.hasUnfinishedRelationships(id, businessDate())) {
      throw new ApartmentConflictException("Apartment has unfinished ownership or occupancy.");
    }
    apartment.retire();
    return response(apartment);
  }

  @Transactional
  public ApartmentResponse restore(UUID id) {
    Apartment apartment = lockApartment(id);
    if (!apartment.isRetired()) throw new ApartmentConflictException("Apartment is already active.");
    apartment.restore();
    return response(apartment);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public List<ApartmentOwnershipResponse> ownershipHistory(UUID id) {
    findOrThrow(id);
    return relationships.ownershipHistory(id);
  }

  @Transactional
  public ApartmentOwnershipResponse transferOwner(UUID id, ApartmentOwnerTransferRequest request) {
    // Match D2's upstream-to-downstream lock order: person before apartment.
    people.lockEligibleApartmentOwner(request.newOwnerId());
    Apartment apartment = lockApartment(id);
    requireActive(apartment);
    ApartmentOwnershipResponse old = relationships.openOwnership(id);
    if (old == null) throw new ApartmentConflictException("Apartment has no open ownership period.");
    if (old.ownerId().equals(request.newOwnerId())) {
      throw new ApartmentConflictException("This person already owns the apartment.");
    }
    if (!request.effectiveDate().isAfter(old.startDate())) {
      throw new ApartmentValidationException("The effective date must be after the open ownership start.");
    }
    return relationships.transfer(old, request.newOwnerId(), request.effectiveDate(), request.changeNote());
  }

  /** The only way to give a new apartment its first owner; later changes use {@link #transferOwner}. */
  @Transactional
  public ApartmentOwnershipResponse assignInitialOwner(UUID id, ApartmentInitialOwnerRequest request) {
    people.lockEligibleApartmentOwner(request.ownerId());
    Apartment apartment = lockApartment(id);
    requireActive(apartment);
    if (relationships.hasAnyOwnership(id)) {
      throw new ApartmentConflictException("Apartment already has an ownership history; use an owner transfer.");
    }
    if (request.startDate().isAfter(businessDate())) {
      throw new ApartmentValidationException("The ownership start date cannot be in the future.");
    }
    // The temporal keys reject an owner who already owns another apartment over the same period.
    return relationships.startFirstOwnership(id, request.ownerId(), request.startDate(), request.changeNote());
  }

  @Transactional
  public ApartmentOccupancyResponse startOccupancy(UUID id, ApartmentOccupancyRequest request) {
    lockOpenHousehold(request.householdId());
    Apartment apartment = lockApartment(id);
    requireActive(apartment);
    if ("OWNER_OCCUPIED".equals(request.occupancyType())) {
      UUID ownerId = relationships.ownerOn(id, request.startDate());
      if (ownerId == null || !households.lockCurrentMembership(
          request.householdId(), ownerId, request.startDate())) {
        throw new ApartmentValidationException("The owner must be a household member on the start date.");
      }
    }
    // PostgreSQL's apartment and household WITHOUT OVERLAPS keys guard concurrent starts.
    return relationships.startOccupancy(id, request.householdId(), request.occupancyType(), request.startDate());
  }

  @Transactional
  public ApartmentOccupancyResponse endOccupancy(UUID id, UUID occupancyId, ApartmentOccupancyEndRequest request) {
    ApartmentOccupancyResponse initial = relationships.occupancy(id, occupancyId);
    if (initial == null) throw new ApartmentNotFoundException("Occupancy was not found under this apartment.");
    // Discover the immutable household key, then acquire locks in the same order as start.
    households.lockHouseholdForOccupancy(initial.householdId())
        .orElseThrow(() -> new ApartmentNotFoundException("Household not found."));
    lockApartment(id);
    ApartmentOccupancyResponse occupancy = relationships.occupancy(id, occupancyId);
    if (occupancy.endDate() != null) throw new ApartmentConflictException("Occupancy is already ended.");
    if (!request.endDate().isAfter(occupancy.startDate())) {
      throw new ApartmentValidationException("The end date must be after the occupancy start date.");
    }
    // The temporal FK also protects dependent temporary-residence records, including cancelled ones.
    return relationships.endOccupancy(occupancyId, request.endDate());
  }

  private void lockOpenHousehold(UUID id) {
    boolean open = households.lockHouseholdForOccupancy(id)
        .orElseThrow(() -> new ApartmentNotFoundException("Household not found."));
    if (!open) {
      throw new ApartmentConflictException("Household is closed.");
    }
  }

  private void requireActive(Apartment apartment) {
    if (apartment.isRetired()) throw new ApartmentConflictException("Apartment is retired.");
  }

  private ApartmentResponse response(Apartment apartment) {
    LocalDate date = businessDate();
    UUID owner = relationships.ownerOn(apartment.getId(), date);
    ApartmentOccupancyResponse occupancy = relationships.currentOccupancies(
        List.of(apartment.getId()), date).stream().findFirst().orElse(null);
    return ApartmentResponse.from(apartment).withRelationships(
        owner == null ? null : new ApartmentResponse.OwnerSummary(owner), occupancy);
  }

  private LocalDate businessDate() {
    return LocalDate.now(BUILDING_ZONE);
  }

  private Apartment lockApartment(UUID id) {
    return repository.findLockedById(id)
        .orElseThrow(() -> new ApartmentNotFoundException("Apartment not found."));
  }

  private Apartment findOrThrow(UUID id) {
    return repository.findById(id)
        .orElseThrow(() -> new ApartmentNotFoundException("Apartment not found."));
  }
}
