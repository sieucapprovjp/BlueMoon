package vn.bluemoon.household.service;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.household.dto.ClosedHouseholdMemberResponse;
import vn.bluemoon.household.dto.HouseholdCloseRequest;
import vn.bluemoon.household.dto.HouseholdCreateRequest;
import vn.bluemoon.household.dto.HouseholdDetailResponse;
import vn.bluemoon.household.dto.HouseholdFilter;
import vn.bluemoon.household.dto.HouseholdHeadTermResponse;
import vn.bluemoon.household.dto.HouseholdHeadTransferRequest;
import vn.bluemoon.household.dto.HouseholdListResponse;
import vn.bluemoon.household.dto.HouseholdMemberAddRequest;
import vn.bluemoon.household.dto.HouseholdMemberEndRequest;
import vn.bluemoon.household.dto.HouseholdMemberListResponse;
import vn.bluemoon.household.dto.HouseholdMemberResponse;
import vn.bluemoon.household.entity.Household;
import vn.bluemoon.household.repository.HouseholdRelationshipRepository;
import vn.bluemoon.household.repository.HouseholdRepository;
import vn.bluemoon.person.entity.Person;
import vn.bluemoon.person.repository.PersonRepository;
import vn.bluemoon.person.service.SearchNameNormalizer;
import vn.bluemoon.temporaryrecord.reference.HouseholdReferenceService;
import vn.bluemoon.common.dto.PageMetadata;

@Service
public class HouseholdService {

  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  private final HouseholdRepository households;
  private final HouseholdRelationshipRepository relationships;
  private final PersonRepository people;
  private final HouseholdReferenceService householdReference;

  public HouseholdService(HouseholdRepository households,
                          HouseholdRelationshipRepository relationships,
                          PersonRepository people,
                          HouseholdReferenceService householdReference) {
    this.households = households;
    this.relationships = relationships;
    this.people = people;
    this.householdReference = householdReference;
  }

  // ---------- list / get ----------

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Page<Household> list(HouseholdFilter filter, Pageable pageable) {
    LocalDate date = businessDate();
    String normalizedQ = null;
    if (filter.q() != null && !filter.q().isBlank()) {
      normalizedQ = SearchNameNormalizer.normalize(filter.q());
      if (normalizedQ.isEmpty()) {
        // input only combining marks -> match nothing
        normalizedQ = "\u0000-never-matches";
      }
    }
    List<UUID> matchingIds = relationships.matchingHouseholdIds(
        normalizedQ, filter.apartmentId(), filter.headPersonId(),
        filter.memberPersonId(), date);
    return households.findAll(buildSpec(filter, matchingIds), pageable);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public HouseholdDetailResponse getById(UUID id) {
    Household h = households.findById(id)
        .orElseThrow(() -> new HouseholdNotFoundException(id));
    return detail(h);
  }

  // ---------- create ----------

  @Transactional
  public HouseholdDetailResponse create(HouseholdCreateRequest request) {
    LocalDate today = businessDate();
    if (request.startDate().isAfter(today)) {
      throw new HouseholdValidationException("startDate must not be after the current business date.");
    }

    // Lock head person (invariant 2: must have email + CCCD)
    lockEligibleHead(request.headPersonId());

    // De-duplicate initial members
    Set<UUID> uniqueMembers = new LinkedHashSet<>(request.memberPersonIds());
    uniqueMembers.remove(request.headPersonId()); // head allowed in list, but no duplicate row

    // Validate members: exist + not archived + no overlap
    for (UUID personId : uniqueMembers) {
      Person member = people.findLockedById(personId)
          .orElseThrow(() -> new HouseholdNotFoundException("Person not found: " + personId));
      if (member.getArchivedAt() != null) {
        throw new HouseholdConflictException("PERSON_ARCHIVED",
            "Person " + personId + " is archived.");
      }
      if (relationships.hasOverlap(personId, request.startDate(), LocalDate.MAX)) {
        throw new HouseholdConflictException("HOUSEHOLD_MEMBERSHIP_OVERLAP",
            "Person " + personId + " already has an overlapping household membership.");
      }
    }
    if (relationships.hasOverlap(request.headPersonId(), request.startDate(), LocalDate.MAX)) {
      throw new HouseholdConflictException("HOUSEHOLD_MEMBERSHIP_OVERLAP",
          "Head person already has an overlapping household membership.");
    }

    Household household = households.saveAndFlush(new Household());

    relationships.insertOpenMembership(household.getId(), request.headPersonId(), request.startDate());
    for (UUID personId : uniqueMembers) {
      relationships.insertOpenMembership(household.getId(), personId, request.startDate());
    }
    relationships.insertOpenHeadTerm(household.getId(), request.headPersonId(), request.startDate());

    return detail(household);
  }

  // ---------- add member ----------

  @Transactional
  public HouseholdMemberResponse addMember(UUID householdId, HouseholdMemberAddRequest request) {
    Household household = lockHousehold(householdId);
    if (household.isClosed()) {
      throw new HouseholdConflictException("HOUSEHOLD_CLOSED", "Household is closed.");
    }

    Person person = people.findLockedById(request.personId())
        .orElseThrow(() -> new HouseholdNotFoundException("Person not found: " + request.personId()));
    if (person.getArchivedAt() != null) {
      throw new HouseholdConflictException("PERSON_ARCHIVED", "Person is archived.");
    }

    UUID openHouseholdId = relationships.findOpenMembershipHouseholdIdExcludingHousehold(
        request.personId(), householdId);

    if (openHouseholdId != null) {
      // Person is in another household
      if (!Boolean.TRUE.equals(request.endPriorMembership())) {
        throw new HouseholdConflictException("HOUSEHOLD_MEMBERSHIP_OVERLAP",
            "Person already has an open membership in another household.");
      }
      // Transfer: check prior head, start date, temporary coverage
      lockHousehold(openHouseholdId);
      HouseholdHeadTermResponse priorHead = relationships.findOpenHeadTerm(openHouseholdId);
      if (priorHead != null && priorHead.personId().equals(request.personId())) {
        throw new HouseholdConflictException("HOUSEHOLD_HEAD_TRANSFER_REQUIRED",
            "The person is currently head of the prior household; transfer head first.");
      }
      HouseholdMemberResponse prior = relationships.findOpenMembership(openHouseholdId, request.personId());
      if (prior == null || !prior.startDate().isBefore(request.startDate())) {
        throw new HouseholdValidationException(
            "Prior open membership startDate must be strictly before the transfer startDate.");
      }
      if (householdReference.hasTemporaryRecordCovering(openHouseholdId, request.personId(),
          request.startDate())) {
        throw new HouseholdConflictException("TEMPORARY_RECORD_COVERAGE_CONFLICT",
            "A temporary record extends past the transfer startDate.");
      }
      relationships.closeOpenMembership(openHouseholdId, request.personId(), request.startDate());
    }

    // Check no overlap within this household (the person may have closed periods here)
    HouseholdMemberResponse existingOpen = relationships.findOpenMembership(householdId, request.personId());
    if (existingOpen != null) {
      throw new HouseholdConflictException("HOUSEHOLD_MEMBERSHIP_OVERLAP",
          "Person already has an open membership in this household.");
    }
    if (relationships.hasOverlap(request.personId(), request.startDate(), LocalDate.MAX)) {
      throw new HouseholdConflictException("HOUSEHOLD_MEMBERSHIP_OVERLAP",
          "Person already has an overlapping household membership.");
    }

    relationships.insertOpenMembership(householdId, request.personId(), request.startDate());
    return relationships.findOpenMembership(householdId, request.personId());
  }

  // ---------- end member ----------

  @Transactional
  public ClosedHouseholdMemberResponse endMember(UUID householdId, UUID memberId,
                                                 HouseholdMemberEndRequest request) {
    Household household = lockHousehold(householdId);
    if (household.isClosed()) {
      throw new HouseholdConflictException("HOUSEHOLD_CLOSED", "Household is closed.");
    }
    HouseholdMemberResponse member = relationships.findMembershipById(householdId, memberId);
    if (member == null) {
      throw new HouseholdNotFoundException("Membership not found under this household.");
    }
    if (member.endDate() != null) {
      throw new HouseholdConflictException("HOUSEHOLD_MEMBERSHIP_ALREADY_ENDED",
          "Membership is already ended.");
    }
    if (!request.endDate().isAfter(member.startDate())) {
      throw new HouseholdValidationException("endDate must be after the membership startDate.");
    }

    // Head-related checks
    HouseholdHeadTermResponse openHead = relationships.findOpenHeadTerm(householdId);
    if (openHead != null && openHead.personId().equals(member.personId())) {
      long otherOpenMembers = relationships.countOpenMembershipsExcluding(householdId, member.personId());
      boolean occupancyAfter = relationships.hasOccupancyOpenOrFuture(householdId, request.endDate());
      if (otherOpenMembers > 0 || occupancyAfter) {
        throw new HouseholdConflictException("HOUSEHOLD_HEAD_TRANSFER_REQUIRED",
            "Transfer headship before ending this membership.");
      }
      if (!request.endDate().isAfter(openHead.startDate())) {
        throw new HouseholdValidationException(
            "endDate must be after the head term startDate when ending the head's membership.");
      }
      relationships.closeOpenHeadTermAt(householdId, request.endDate());
    }

    // Temporary-record coverage check (including cancelled rows per contract)
    if (householdReference.hasTemporaryRecordCovering(householdId, member.personId(), request.endDate())) {
      throw new HouseholdConflictException("TEMPORARY_RECORD_COVERAGE_CONFLICT",
          "A temporary record extends past the proposed endDate.");
    }

    relationships.closeOpenMembership(householdId, member.personId(), request.endDate());

    return new ClosedHouseholdMemberResponse(
        member.id(), member.householdId(), member.personId(), member.fullName(),
        member.startDate(), request.endDate(), member.createdAt());
  }

  // ---------- head history ----------

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public List<HouseholdHeadTermResponse> headHistory(UUID householdId) {
    households.findById(householdId)
        .orElseThrow(() -> new HouseholdNotFoundException(householdId));
    return relationships.listHeadTerms(householdId);
  }

  // ---------- transfer head ----------

  @Transactional
  public HouseholdHeadTermResponse transferHead(UUID householdId, HouseholdHeadTransferRequest request) {
    Household household = lockHousehold(householdId);
    if (household.isClosed()) {
      throw new HouseholdConflictException("HOUSEHOLD_CLOSED", "Household is closed.");
    }

    HouseholdHeadTermResponse currentHead = relationships.findOpenHeadTerm(householdId);
    if (currentHead == null) {
      throw new HouseholdConflictException("HOUSEHOLD_HEAD_CONFLICT", "No open head term.");
    }
    if (currentHead.personId().equals(request.newHeadPersonId())) {
      throw new HouseholdConflictException("HOUSEHOLD_HEAD_CONFLICT",
          "New head is already the current head.");
    }
    if (!request.effectiveDate().isAfter(currentHead.startDate())) {
      throw new HouseholdValidationException(
          "effectiveDate must be strictly after the current head term startDate.");
    }

    // Lock + validate new head (invariant 2)
    Person newHead = lockEligibleHead(request.newHeadPersonId());

    // New head must have a membership covering [effectiveDate, infinity)
    HouseholdMemberResponse newHeadMembership = relationships.findOpenMembership(householdId, newHead.getId());
    if (newHeadMembership == null
        || newHeadMembership.startDate().isAfter(request.effectiveDate())) {
      throw new HouseholdValidationException(
          "New head lacks a household membership covering the effective date.");
    }

    relationships.closeOpenHeadTermAt(householdId, request.effectiveDate());
    relationships.insertOpenHeadTerm(householdId, newHead.getId(), request.effectiveDate());

    return relationships.findOpenHeadTerm(householdId);
  }

  // ---------- close household ----------

  @Transactional
  public HouseholdDetailResponse close(UUID householdId, HouseholdCloseRequest request) {
    Household household = lockHousehold(householdId);
    if (household.isClosed()) {
      throw new HouseholdConflictException("HOUSEHOLD_ALREADY_CLOSED", "Household is already closed.");
    }
    LocalDate today = businessDate();
    if (relationships.hasAnyOpenMembershipOrOccupancyAfter(householdId, today)) {
      throw new HouseholdConflictException("HOUSEHOLD_ACTIVE_RELATIONSHIPS",
          "Membership, head term, or occupancy is still open or ends after today.");
    }
    household.close(request.closeReason());
    return detail(household);
  }

  // ---------- helpers ----------

  private Person lockEligibleHead(UUID personId) {
    Person person = people.findLockedById(personId)
        .orElseThrow(() -> new HouseholdNotFoundException("Person not found: " + personId));
    if (person.getArchivedAt() != null) {
      throw new HouseholdConflictException("PERSON_ARCHIVED", "Head person is archived.");
    }
    if (person.getEmail() == null || person.getNationalId() == null) {
      throw new HouseholdValidationException("Head person must have email and CCCD.");
    }
    return person;
  }

  private Household lockHousehold(UUID householdId) {
    return households.findLockedById(householdId)
        .orElseThrow(() -> new HouseholdNotFoundException(householdId));
  }

  private HouseholdDetailResponse detail(Household household) {
    LocalDate today = businessDate();
    HouseholdHeadTermResponse openHead = relationships.findOpenHeadTerm(household.getId());
    HouseholdDetailResponse.HeadSummary head = openHead == null ? null
        : new HouseholdDetailResponse.HeadSummary(
            openHead.id(), openHead.personId(), openHead.fullName(), openHead.startDate());
    HouseholdDetailResponse.OccupancySummary occupancy =
        relationships.findCurrentOccupancy(household.getId(), today);
    List<HouseholdMemberResponse> members = relationships.listMemberships(household.getId());
    long active = members.stream().filter(m -> m.endDate() == null).count();
    return HouseholdDetailResponse.from(household, head, occupancy, active, members);
  }

    private Specification<Household> buildSpec(HouseholdFilter filter, List<UUID> matchingIds) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (filter.status() != null) {
        if ("ACTIVE".equalsIgnoreCase(filter.status())) {
          predicates.add(cb.isNull(root.get("closedAt")));
        } else if ("CLOSED".equalsIgnoreCase(filter.status())) {
          predicates.add(cb.isNotNull(root.get("closedAt")));
        } else {
          throw new HouseholdValidationException("Unsupported status filter: " + filter.status());
        }
      }
      if (matchingIds != null) {
        predicates.add(matchingIds.isEmpty()
            ? cb.disjunction()
            : root.get("id").in(matchingIds));
      }
      return cb.and(predicates.toArray(new Predicate[0]));
    };
  }

  private LocalDate businessDate() {
    return LocalDate.now(BUILDING_ZONE);
  }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public HouseholdMemberListResponse listMembers(
      UUID householdId, String status, UUID personId,
      LocalDate dateFrom, LocalDate dateTo,
      int page, int size) {
    // Validate page/size theo contract (1-100)
    if (page < 0) throw new HouseholdValidationException("page must be >= 0.");
    if (size < 1 || size > 100) {
      throw new HouseholdValidationException("size must be between 1 and 100.");
    }
    if (dateFrom != null && dateTo != null && !dateFrom.isBefore(dateTo)) {
      throw new HouseholdValidationException("dateFrom must be before dateTo.");
    }

    households.findById(householdId)
        .orElseThrow(() -> new HouseholdNotFoundException(householdId));

    long total = relationships.countMemberships(householdId, status, personId, dateFrom, dateTo);
    List<HouseholdMemberResponse> items = relationships.listMembershipsPaginated(
        householdId, status, personId, dateFrom, dateTo, page * size, size);
    int totalPages = size == 0 ? 0 : (int) Math.ceil((double) total / size);

    PageMetadata metadata = new PageMetadata(page, size, total, totalPages);
    return new HouseholdMemberListResponse(items, metadata);
  }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public HouseholdListResponse listDetails(HouseholdFilter filter, Pageable pageable) {
    LocalDate date = businessDate();
    String normalizedQ = null;
    if (filter.q() != null && !filter.q().isBlank()) {
      normalizedQ = SearchNameNormalizer.normalize(filter.q());
      if (normalizedQ.isEmpty()) normalizedQ = "\u0000-never-matches";
    }
    List<UUID> matchingIds = relationships.matchingHouseholdIds(
        normalizedQ, filter.apartmentId(), filter.headPersonId(),
        filter.memberPersonId(), date);
    Page<Household> page = households.findAll(buildSpec(filter, matchingIds), pageable);

    List<UUID> ids = page.getContent().stream().map(Household::getId).toList();
    var heads = relationships.currentHeadsBatch(ids, date);
    var occupancies = relationships.currentOccupanciesBatch(ids, date);
    var membersByHousehold = relationships.membershipsBatch(ids);

    List<HouseholdDetailResponse> items = page.getContent().stream()
        .map(h -> {
          List<HouseholdMemberResponse> members =
              membersByHousehold.getOrDefault(h.getId(), List.of());
          long active = members.stream().filter(m -> m.endDate() == null).count();
          return HouseholdDetailResponse.from(
              h, heads.get(h.getId()), occupancies.get(h.getId()), active, members);
        })
        .toList();

    PageMetadata metadata = new PageMetadata(
        page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    return new HouseholdListResponse(items, metadata);
  }
}