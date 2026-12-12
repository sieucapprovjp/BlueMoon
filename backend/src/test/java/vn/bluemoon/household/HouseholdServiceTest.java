package vn.bluemoon.household;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import vn.bluemoon.household.dto.HouseholdCloseRequest;
import vn.bluemoon.household.dto.HouseholdCreateRequest;
import vn.bluemoon.household.dto.HouseholdHeadTransferRequest;
import vn.bluemoon.household.dto.HouseholdMemberAddRequest;
import vn.bluemoon.household.repository.HouseholdRepository;
import vn.bluemoon.household.repository.HouseholdRepository.HeadTermRow;
import vn.bluemoon.household.repository.HouseholdRepository.MembershipRow;
import vn.bluemoon.household.repository.HouseholdRepository.PersonRef;
import vn.bluemoon.household.service.HouseholdException;
import vn.bluemoon.household.service.HouseholdService;

class HouseholdServiceTest {
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
  private final HouseholdRepository repo = mock(HouseholdRepository.class);
  private HouseholdService service;
  private final UUID household = UUID.randomUUID();
  private final UUID head = UUID.randomUUID();
  private final UUID other = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = newService(repo, Clock.fixed(Instant.parse("2026-12-12T05:00:00Z"), ZoneOffset.UTC));
    when(repo.lockHousehold(household)).thenReturn(Optional.of(true));
  }

  private static HouseholdService newService(HouseholdRepository repo, Clock clock) {
    try {
      var ctor = HouseholdService.class.getDeclaredConstructor(HouseholdRepository.class, Clock.class);
      ctor.setAccessible(true);
      return ctor.newInstance(repo, clock);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private HouseholdCreateRequest create(LocalDate start, List<UUID> members) {
    var r = new HouseholdCreateRequest();
    r.headPersonId = head;
    r.startDate = start;
    r.memberPersonIds = members;
    return r;
  }

  private void assertFails(Runnable action, HttpStatus status, String code) {
    assertThatThrownBy(action::run).isInstanceOfSatisfying(HouseholdException.class, e -> {
      assertThat(e.status()).isEqualTo(status);
      assertThat(e.code()).isEqualTo(code);
    });
  }

  @Test
  void createRejectsFutureStartDuplicatesAndMissingPeople() {
    assertFails(() -> service.create(create(TODAY.plusDays(1), null)), HttpStatus.UNPROCESSABLE_ENTITY,
        "VALIDATION_FAILED");
    assertFails(() -> service.create(create(TODAY, List.of(other, other))), HttpStatus.UNPROCESSABLE_ENTITY,
        "VALIDATION_FAILED");
    when(repo.lockPeople(anyCollection())).thenReturn(List.of(new PersonRef(head, false, true, true)));
    assertFails(() -> service.create(create(TODAY, List.of(other))), HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
    verify(repo, never()).insertHousehold(any());
  }

  @Test
  void createRequiresAnActiveHeadWithEmailAndCccd() {
    when(repo.lockPeople(anyCollection())).thenReturn(List.of(new PersonRef(head, true, true, true)));
    assertFails(() -> service.create(create(TODAY, null)), HttpStatus.CONFLICT, "PERSON_ARCHIVED");
    when(repo.lockPeople(anyCollection())).thenReturn(List.of(new PersonRef(head, false, true, false)));
    assertFails(() -> service.create(create(TODAY, null)), HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED");
  }

  @Test
  void createInsertsOneMembershipPerPersonAndTheHeadTerm() {
    UUID created = UUID.randomUUID();
    when(repo.lockPeople(anyCollection())).thenReturn(List.of(new PersonRef(head, false, true, true),
        new PersonRef(other, false, false, false)));
    when(repo.insertHousehold(any())).thenReturn(created);
    when(repo.findHousehold(created, TODAY)).thenReturn(Optional.of(new vn.bluemoon.household.dto.HouseholdResponse(
        created, "ACTIVE", null, null, 2, null, null, Instant.now(), Instant.now())));
    service.create(create(TODAY, List.of(other, head)));
    verify(repo).insertMembership(created, head, TODAY, null);
    verify(repo).insertMembership(created, other, TODAY, null);
    verify(repo).insertHeadTerm(created, head, TODAY, null);
  }

  @Test
  void closedHouseholdsRejectMutations() {
    when(repo.lockHousehold(household)).thenReturn(Optional.of(false));
    var add = new HouseholdMemberAddRequest();
    add.personId = other;
    add.startDate = TODAY;
    assertFails(() -> service.addMember(household, add), HttpStatus.CONFLICT, "HOUSEHOLD_CLOSED");
    var close = new HouseholdCloseRequest();
    close.closeReason = "moved";
    assertFails(() -> service.close(household, close), HttpStatus.CONFLICT, "HOUSEHOLD_ALREADY_CLOSED");
  }

  @Test
  void endingTheHeadWhileOthersRemainRequiresAHeadTransfer() {
    UUID membership = UUID.randomUUID();
    when(repo.lockMembership(household, membership)).thenReturn(Optional.of(
        new MembershipRow(membership, household, head, TODAY.minusDays(30), null)));
    when(repo.lockOpenHeadTerm(household)).thenReturn(Optional.of(new HeadTermRow(UUID.randomUUID(), head,
        TODAY.minusDays(30))));
    when(repo.countOtherOpenMemberships(household, membership)).thenReturn(1);
    assertFails(() -> service.endMember(household, membership, TODAY), HttpStatus.CONFLICT,
        "HOUSEHOLD_HEAD_TRANSFER_REQUIRED");
    verify(repo, never()).endMembership(any(), any());
  }

  @Test
  void endingTheSoleHeadEndsTheHeadTermFirst() {
    UUID membership = UUID.randomUUID();
    UUID term = UUID.randomUUID();
    when(repo.lockMembership(household, membership)).thenReturn(Optional.of(
        new MembershipRow(membership, household, head, TODAY.minusDays(30), null)));
    when(repo.lockOpenHeadTerm(household)).thenReturn(Optional.of(new HeadTermRow(term, head, TODAY.minusDays(30))));
    when(repo.findMember(membership, TODAY)).thenReturn(Optional.of(
        new vn.bluemoon.household.dto.HouseholdMemberResponse(membership, household, head, "A", null, false,
            TODAY.minusDays(30), TODAY, Instant.now())));
    service.endMember(household, membership, TODAY);
    var order = org.mockito.Mockito.inOrder(repo);
    order.verify(repo).endHeadTerm(term, TODAY);
    order.verify(repo).endMembership(membership, TODAY);
  }

  @Test
  void endingAnAlreadyEndedMembershipOrBeforeItsStartFails() {
    UUID ended = UUID.randomUUID();
    when(repo.lockMembership(household, ended)).thenReturn(Optional.of(
        new MembershipRow(ended, household, other, TODAY.minusDays(30), TODAY.minusDays(1))));
    assertFails(() -> service.endMember(household, ended, TODAY), HttpStatus.CONFLICT,
        "HOUSEHOLD_MEMBERSHIP_ALREADY_ENDED");
    UUID open = UUID.randomUUID();
    when(repo.lockMembership(household, open)).thenReturn(Optional.of(
        new MembershipRow(open, household, other, TODAY, null)));
    assertFails(() -> service.endMember(household, open, TODAY), HttpStatus.UNPROCESSABLE_ENTITY,
        "VALIDATION_FAILED");
  }

  @Test
  void headTransferValidatesCurrentHeadMembershipAndDate() {
    UUID term = UUID.randomUUID();
    var request = new HouseholdHeadTransferRequest();
    request.newHeadPersonId = other;
    request.effectiveDate = TODAY;
    when(repo.lockOpenHeadTerm(household)).thenReturn(Optional.empty());
    assertFails(() -> service.transferHead(household, request), HttpStatus.CONFLICT, "HOUSEHOLD_HEAD_CONFLICT");
    when(repo.lockOpenHeadTerm(household)).thenReturn(Optional.of(new HeadTermRow(term, other, TODAY.minusDays(5))));
    assertFails(() -> service.transferHead(household, request), HttpStatus.CONFLICT, "HOUSEHOLD_HEAD_CONFLICT");
    when(repo.lockOpenHeadTerm(household)).thenReturn(Optional.of(new HeadTermRow(term, head, TODAY.minusDays(5))));
    when(repo.lockPeople(anyCollection())).thenReturn(List.of(new PersonRef(other, false, true, true)));
    assertFails(() -> service.transferHead(household, request), HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED");
    when(repo.membershipCoversFrom(household, other, TODAY)).thenReturn(true);
    UUID newTerm = UUID.randomUUID();
    when(repo.insertHeadTerm(household, other, TODAY, null)).thenReturn(newTerm);
    when(repo.findHeadTerm(newTerm)).thenReturn(Optional.of(new vn.bluemoon.household.dto.HouseholdHeadTermResponse(
        newTerm, household, other, "B", TODAY, null, Instant.now())));
    service.transferHead(household, request);
    verify(repo).endHeadTerm(term, TODAY);
  }

  @Test
  void closingNeedsEveryRelationshipEnded() {
    var close = new HouseholdCloseRequest();
    close.closeReason = "  all moved out  ";
    when(repo.hasRelationshipOpenOrAfter(household, TODAY)).thenReturn(true);
    assertFails(() -> service.close(household, close), HttpStatus.CONFLICT, "HOUSEHOLD_ACTIVE_RELATIONSHIPS");
    when(repo.hasRelationshipOpenOrAfter(household, TODAY)).thenReturn(false);
    when(repo.findHousehold(household, TODAY)).thenReturn(Optional.of(new vn.bluemoon.household.dto.HouseholdResponse(
        household, "CLOSED", null, null, 0, Instant.now(), "all moved out", Instant.now(), Instant.now())));
    service.close(household, close);
    verify(repo).closeHousehold(household, "all moved out", null);
  }
}
