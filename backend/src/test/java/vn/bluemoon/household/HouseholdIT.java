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
import vn.bluemoon.household.dto.HouseholdCreateRequest;
import vn.bluemoon.household.dto.HouseholdDetailResponse;
import vn.bluemoon.household.dto.HouseholdHeadTransferRequest;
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

  private Person person(String name, String email, String cccd) {
    Person p = new Person();
    p.setFullName(name);
    p.setEmail(email);
    p.setNationalId(cccd);
    return people.save(p);
  }
}