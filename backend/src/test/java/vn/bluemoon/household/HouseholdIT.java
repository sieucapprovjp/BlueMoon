package vn.bluemoon.household;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.household.dto.ClosedHouseholdMemberResponse;
import vn.bluemoon.household.dto.HouseholdCloseRequest;
import vn.bluemoon.household.dto.HouseholdCreateRequest;
import vn.bluemoon.household.dto.HouseholdDetailResponse;
import vn.bluemoon.household.dto.HouseholdHeadTransferRequest;
import vn.bluemoon.household.dto.HouseholdMemberAddRequest;
import vn.bluemoon.household.dto.HouseholdMemberEndRequest;
import vn.bluemoon.household.service.HouseholdConflictException;
import vn.bluemoon.household.service.HouseholdService;
import vn.bluemoon.household.service.HouseholdValidationException;
import vn.bluemoon.person.entity.Person;
import vn.bluemoon.person.repository.PersonRepository;

@SpringBootTest
@Transactional
class HouseholdIT {

  @Autowired HouseholdService service;
  @Autowired PersonRepository people;

  @Test
  void create_requiresHeadWithEmailAndCccd() {
    Person head = person("Head", null, null);
    HouseholdCreateRequest req = new HouseholdCreateRequest(head.getId(), LocalDate.now(), List.of());
    assertThatThrownBy(() -> service.create(req))
        .isInstanceOf(HouseholdValidationException.class)
        .hasMessageContaining("email and CCCD");
  }

  @Test
  void create_rejectsOverlappingMembership() {
    Person head = person("Head", "head@x.com", "012345678901");
    Person member = person("Member", "m@x.com", "012345678902");

    service.create(new HouseholdCreateRequest(
        head.getId(), LocalDate.now(), List.of(member.getId())));

    assertThatThrownBy(() -> service.create(new HouseholdCreateRequest(
        head.getId(), LocalDate.now(), List.of(member.getId()))))
        .isInstanceOf(HouseholdConflictException.class)
        .satisfies(ex -> assertThat(((HouseholdConflictException) ex).getCode())
            .isEqualTo("HOUSEHOLD_MEMBERSHIP_OVERLAP"));
  }

  @Test
  void transferHead_requiresMembershipCoveringEffectiveDate() {
    Person head = person("Head", "h@x.com", "012345678903");
    Person future = person("Future", "f@x.com", "012345678904");
    HouseholdDetailResponse h = service.create(new HouseholdCreateRequest(
        head.getId(), LocalDate.now(), List.of()));

    // effectiveDate phải strictly after current head term startDate (today),
    // nhưng future CHƯA có membership trong household này
    // → service phải báo lỗi "membership covering"
    assertThatThrownBy(() -> service.transferHead(h.id(),
        new HouseholdHeadTransferRequest(future.getId(), LocalDate.now().plusDays(1))))
        .isInstanceOf(HouseholdValidationException.class)
        .hasMessageContaining("membership covering");
  }

  @Test
  void endMember_headOfLastMember_endsHeadTerm() {
    Person head = person("Head", "h@x.com", "012345678905");
    HouseholdDetailResponse h = service.create(new HouseholdCreateRequest(
        head.getId(), LocalDate.now(), List.of()));

    UUID memberId = h.currentMembers().get(0).id();
    ClosedHouseholdMemberResponse ended = service.endMember(h.id(), memberId,
        new HouseholdMemberEndRequest(LocalDate.now().plusDays(1)));
    assertThat(ended.endDate()).isEqualTo(LocalDate.now().plusDays(1));
  }

    @Test
  void transferHead_success() {
    Person head = person("Head", "h1@x.com", "012345678911");
    Person newHead = person("New", "n1@x.com", "012345678912");
    HouseholdDetailResponse h = service.create(new HouseholdCreateRequest(
        head.getId(), LocalDate.now().minusDays(10), List.of(newHead.getId())));

    var term = service.transferHead(h.id(),
        new HouseholdHeadTransferRequest(newHead.getId(), LocalDate.now()));

    assertThat(term.personId()).isEqualTo(newHead.getId());
    assertThat(term.startDate()).isEqualTo(LocalDate.now());
  }

  @Test
  void addMember_transferFromOtherHousehold_success() {
    Person head1 = person("H1", "h1b@x.com", "012345678921");
    Person head2 = person("H2", "h2b@x.com", "012345678922");
    Person mover = person("Mover", "m1@x.com", "012345678923");

    HouseholdDetailResponse h1 = service.create(new HouseholdCreateRequest(
        head1.getId(), LocalDate.now().minusDays(10), List.of(mover.getId())));
    HouseholdDetailResponse h2 = service.create(new HouseholdCreateRequest(
        head2.getId(), LocalDate.now().minusDays(10), List.of()));

    var newMembership = service.addMember(h2.id(),
        new HouseholdMemberAddRequest(mover.getId(), LocalDate.now(), true));

    assertThat(newMembership.personId()).isEqualTo(mover.getId());
    assertThat(newMembership.endDate()).isNull();

    // old membership should be closed at transfer date
    var h1Members = service.listMembers(h1.id(), null, mover.getId(),
        null, null, 0, 20).items();
    assertThat(h1Members).hasSize(1);
    assertThat(h1Members.get(0).endDate()).isEqualTo(LocalDate.now());
  }

  @Test
  void close_success_whenAllRelationshipsEnded() {
    Person head = person("Head", "h3@x.com", "012345678931");
    HouseholdDetailResponse h = service.create(new HouseholdCreateRequest(
        head.getId(), LocalDate.now().minusDays(10), List.of()));

    // end the only membership (which ends head term too)
    var members = service.listMembers(h.id(), "ACTIVE", null, null, null, 0, 20).items();
    service.endMember(h.id(), members.get(0).id(),
        new HouseholdMemberEndRequest(LocalDate.now()));

    var closed = service.close(h.id(), new HouseholdCloseRequest("Moved out"));
    assertThat(closed.status()).isEqualTo("CLOSED");
    assertThat(closed.closeReason()).isEqualTo("Moved out");
  }

  @Test
  void endMember_withOtherMembers_requiresTransfer() {
    Person head = person("Head", "h4@x.com", "012345678941");
    Person other = person("Other", "o4@x.com", "012345678942");
    HouseholdDetailResponse h = service.create(new HouseholdCreateRequest(
        head.getId(), LocalDate.now().minusDays(10), List.of(other.getId())));

    var headMembership = service.listMembers(h.id(), "ACTIVE", head.getId(),
        null, null, 0, 20).items().get(0);

    assertThatThrownBy(() -> service.endMember(h.id(), headMembership.id(),
        new HouseholdMemberEndRequest(LocalDate.now())))
        .isInstanceOf(HouseholdConflictException.class)
        .satisfies(ex -> assertThat(((HouseholdConflictException) ex).getCode())
            .isEqualTo("HOUSEHOLD_HEAD_TRANSFER_REQUIRED"));
  }

  private Person person(String name, String email, String cccd) {
    Person p = new Person();
    p.setFullName(name);
    p.setEmail(email);
    p.setNationalId(cccd);
    return people.save(p);
  }
}