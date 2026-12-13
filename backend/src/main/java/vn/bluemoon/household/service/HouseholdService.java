package vn.bluemoon.household.service;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.common.security.CurrentActor;
import vn.bluemoon.household.dto.HouseholdCloseRequest;
import vn.bluemoon.household.dto.HouseholdCreateRequest;
import vn.bluemoon.household.dto.HouseholdDetailResponse;
import vn.bluemoon.household.dto.HouseholdFilter;
import vn.bluemoon.household.dto.HouseholdHeadTermResponse;
import vn.bluemoon.household.dto.HouseholdHeadTransferRequest;
import vn.bluemoon.household.dto.HouseholdListResponse;
import vn.bluemoon.household.dto.HouseholdMemberAddRequest;
import vn.bluemoon.household.dto.HouseholdMemberFilter;
import vn.bluemoon.household.dto.HouseholdMemberListResponse;
import vn.bluemoon.household.dto.HouseholdMemberResponse;
import vn.bluemoon.household.repository.HouseholdRepository;
import vn.bluemoon.household.repository.HouseholdRepository.HeadTermRow;
import vn.bluemoon.household.repository.HouseholdRepository.MembershipRow;
import vn.bluemoon.household.repository.HouseholdRepository.PersonRef;

/**
 * C3 household core (cross-row invariants 1 and 2). Every mutation takes the household row lock first so
 * membership, head and closure changes are serialized; V2's temporal constraints remain the last guard.
 */
@Service
@Transactional
public class HouseholdService {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private final HouseholdRepository repository;
  private final Clock clock;

  @Autowired
  public HouseholdService(HouseholdRepository repository) {
    this(repository, Clock.systemUTC());
  }

  HouseholdService(HouseholdRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  public HouseholdDetailResponse create(HouseholdCreateRequest request) {
    LocalDate today = today();
    if (request.startDate.isAfter(today)) {
      throw HouseholdException.invalid("startDate", "The start date must not be after the current business date.");
    }
    Set<UUID> ids = new LinkedHashSet<>();
    ids.add(request.headPersonId);
    if (request.memberPersonIds != null) {
      Set<UUID> distinct = new LinkedHashSet<>(request.memberPersonIds);
      if (distinct.size() != request.memberPersonIds.size()) {
        throw HouseholdException.invalid("memberPersonIds", "Member ids must not repeat.");
      }
      ids.addAll(distinct);
    }
    List<PersonRef> people = repository.lockPeople(ids);
    if (people.size() != ids.size()) throw HouseholdException.notFound("A referenced person does not exist.");
    requireNotArchived(people);
    requireHeadEligible(people.stream().filter(p -> p.id().equals(request.headPersonId)).findFirst().orElseThrow(),
        "headPersonId");
    UUID actor = CurrentActor.accountIdOrNull();
    UUID householdId = repository.insertHousehold(actor);
    guarded(() -> {
      for (UUID personId : ids) repository.insertMembership(householdId, personId, request.startDate, actor);
      return repository.insertHeadTerm(householdId, request.headPersonId, request.startDate, actor);
    }, "HOUSEHOLD_MEMBERSHIP_OVERLAP", "A member already has an overlapping household membership.");
    return detail(householdId, today);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public HouseholdListResponse list(HouseholdFilter filter) {
    LocalDate today = today();
    long count = repository.countHouseholds(filter, today);
    return new HouseholdListResponse(repository.listHouseholds(filter, today), filter.page(), filter.size(), count,
        (count + filter.size() - 1) / filter.size());
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public HouseholdDetailResponse get(UUID id) {
    return detail(id, today());
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public HouseholdMemberListResponse listMembers(UUID householdId, HouseholdMemberFilter filter) {
    LocalDate today = today();
    if (repository.findHousehold(householdId, today).isEmpty()) throw notFoundHousehold();
    long count = repository.countMembers(householdId, filter);
    return new HouseholdMemberListResponse(repository.listMembers(householdId, filter, today), filter.page(),
        filter.size(), count, (count + filter.size() - 1) / filter.size());
  }

  public HouseholdMemberResponse addMember(UUID householdId, HouseholdMemberAddRequest request) {
    LocalDate today = today();
    lockOpenHousehold(householdId);
    List<PersonRef> people = repository.lockPeople(List.of(request.personId));
    if (people.isEmpty()) throw HouseholdException.notFound("The person does not exist.");
    requireNotArchived(people);
    UUID actor = CurrentActor.accountIdOrNull();
    if (Boolean.TRUE.equals(request.endPriorMembership)) {
      Optional<MembershipRow> prior = repository.lockOpenMembership(request.personId);
      if (prior.isPresent()) {
        MembershipRow row = prior.get();
        if (row.householdId().equals(householdId)) {
          throw HouseholdException.conflict("HOUSEHOLD_MEMBERSHIP_OVERLAP",
              "The person already belongs to this household.");
        }
        if (!row.startDate().isBefore(request.startDate)) {
          throw HouseholdException.invalid("startDate", "The prior membership must start before the start date.");
        }
        Optional<HeadTermRow> priorHead = repository.lockOpenHeadTerm(row.householdId());
        if (priorHead.isPresent() && priorHead.get().personId().equals(request.personId)) {
          throw HouseholdException.conflict("HOUSEHOLD_HEAD_TRANSFER_REQUIRED",
              "The person heads the prior household; transfer headship first.");
        }
        guarded(() -> {
          repository.endMembership(row.id(), request.startDate);
          return null;
        }, "HOUSEHOLD_MEMBERSHIP_OVERLAP", "The membership overlaps an existing period.");
      }
    }
    UUID id = guarded(() -> repository.insertMembership(householdId, request.personId, request.startDate, actor),
        "HOUSEHOLD_MEMBERSHIP_OVERLAP", "The person already has an overlapping household membership.");
    repository.touchHousehold(householdId, actor);
    return repository.findMember(id, today).orElseThrow();
  }

  public HouseholdMemberResponse endMember(UUID householdId, UUID membershipId, LocalDate endDate) {
    LocalDate today = today();
    lockOpenHousehold(householdId);
    MembershipRow row = repository.lockMembership(householdId, membershipId)
        .orElseThrow(() -> HouseholdException.notFound("The household membership does not exist."));
    if (row.endDate() != null) {
      throw HouseholdException.conflict("HOUSEHOLD_MEMBERSHIP_ALREADY_ENDED", "The membership already ended.");
    }
    if (!endDate.isAfter(row.startDate())) {
      throw HouseholdException.invalid("endDate", "The end date must be after the membership start date.");
    }
    Optional<HeadTermRow> head = repository.lockOpenHeadTerm(householdId)
        .filter(term -> term.personId().equals(row.personId()));
    if (head.isPresent()) {
      if (repository.countOtherOpenMemberships(householdId, membershipId) > 0
          || repository.hasOccupancyOpenOrAfter(householdId, endDate)) {
        throw HouseholdException.conflict("HOUSEHOLD_HEAD_TRANSFER_REQUIRED",
            "The head cannot leave while others or an apartment occupancy remain; transfer headship first.");
      }
      if (!endDate.isAfter(head.get().startDate())) {
        throw HouseholdException.invalid("endDate", "The end date must be after the head term start date.");
      }
      // The head term references the membership, so it must be shortened first.
      repository.endHeadTerm(head.get().id(), endDate);
    }
    guarded(() -> {
      repository.endMembership(membershipId, endDate);
      return null;
    }, "TEMPORARY_RECORD_COVERAGE_CONFLICT", "A temporary record still depends on this membership.");
    repository.touchHousehold(householdId, CurrentActor.accountIdOrNull());
    return repository.findMember(membershipId, today).orElseThrow();
  }

  @Transactional(readOnly = true)
  public List<HouseholdHeadTermResponse> headHistory(UUID householdId) {
    if (repository.findHousehold(householdId, today()).isEmpty()) throw notFoundHousehold();
    return repository.headHistory(householdId);
  }

  public HouseholdHeadTermResponse transferHead(UUID householdId, HouseholdHeadTransferRequest request) {
    lockOpenHousehold(householdId);
    HeadTermRow current = repository.lockOpenHeadTerm(householdId).orElseThrow(() -> HouseholdException
        .conflict("HOUSEHOLD_HEAD_CONFLICT", "The household has no open head term."));
    if (current.personId().equals(request.newHeadPersonId)) {
      throw HouseholdException.conflict("HOUSEHOLD_HEAD_CONFLICT", "The person already heads the household.");
    }
    List<PersonRef> people = repository.lockPeople(List.of(request.newHeadPersonId));
    if (people.isEmpty()) throw HouseholdException.notFound("The person does not exist.");
    requireNotArchived(people);
    requireHeadEligible(people.get(0), "newHeadPersonId");
    if (!request.effectiveDate.isAfter(current.startDate())) {
      throw HouseholdException.invalid("effectiveDate", "The date must be after the current head term start date.");
    }
    if (!repository.membershipCoversFrom(householdId, request.newHeadPersonId, request.effectiveDate)) {
      throw HouseholdException.invalid("newHeadPersonId",
          "The new head must be a member from the effective date onward.");
    }
    UUID actor = CurrentActor.accountIdOrNull();
    repository.endHeadTerm(current.id(), request.effectiveDate);
    UUID termId = guarded(() -> repository.insertHeadTerm(householdId, request.newHeadPersonId,
        request.effectiveDate, actor), "HOUSEHOLD_HEAD_CONFLICT", "The head term conflicts with an existing term.");
    repository.touchHousehold(householdId, actor);
    return repository.findHeadTerm(termId).orElseThrow();
  }

  public HouseholdDetailResponse close(UUID householdId, HouseholdCloseRequest request) {
    LocalDate today = today();
    boolean open = repository.lockHousehold(householdId).orElseThrow(HouseholdService::notFoundHousehold);
    if (!open) throw HouseholdException.conflict("HOUSEHOLD_ALREADY_CLOSED", "The household is already closed.");
    if (repository.hasRelationshipOpenOrAfter(householdId, today)) {
      throw HouseholdException.conflict("HOUSEHOLD_ACTIVE_RELATIONSHIPS",
          "End every membership, head term and occupancy before closing the household.");
    }
    repository.closeHousehold(householdId, request.closeReason.trim(), CurrentActor.accountIdOrNull());
    return detail(householdId, today);
  }

  // ---- helpers -----------------------------------------------------------------------------------

  private HouseholdDetailResponse detail(UUID id, LocalDate today) {
    return HouseholdDetailResponse.of(repository.findHousehold(id, today).orElseThrow(HouseholdService::notFoundHousehold),
        repository.currentMembers(id, today));
  }

  private void lockOpenHousehold(UUID id) {
    boolean open = repository.lockHousehold(id).orElseThrow(HouseholdService::notFoundHousehold);
    if (!open) throw HouseholdException.conflict("HOUSEHOLD_CLOSED", "The household is closed.");
  }

  private static void requireNotArchived(List<PersonRef> people) {
    if (people.stream().anyMatch(PersonRef::archived)) {
      throw HouseholdException.conflict("PERSON_ARCHIVED", "An archived person cannot join a household.");
    }
  }

  private static void requireHeadEligible(PersonRef person, String field) {
    if (!person.hasEmail() || !person.hasNationalId()) {
      throw HouseholdException.invalid(field, "A household head needs a normalized email and a 12-digit CCCD.");
    }
  }

  private static HouseholdException notFoundHousehold() {
    return HouseholdException.notFound("The household does not exist.");
  }

  private LocalDate today() {
    return LocalDate.now(clock.withZone(BUILDING_ZONE));
  }

  /** Maps constraint SQLSTATEs only; database messages and resident values are never returned. */
  private static <T> T guarded(Supplier<T> action, String overlapCode, String overlapMessage) {
    try {
      return action.get();
    } catch (DataIntegrityViolationException ex) {
      for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
        if (cause instanceof SQLException sql) {
          String state = sql.getSQLState();
          if ("23P01".equals(state) || "23505".equals(state)) {
            throw HouseholdException.conflict(overlapCode, overlapMessage);
          }
          if ("23503".equals(state)) {
            // Only temporal references (dependent temporary records) can fail here; parents are locked.
            throw HouseholdException.conflict("TEMPORARY_RECORD_COVERAGE_CONFLICT",
                "A temporary record still depends on the affected period.");
          }
        }
      }
      throw ex;
    }
  }
}
