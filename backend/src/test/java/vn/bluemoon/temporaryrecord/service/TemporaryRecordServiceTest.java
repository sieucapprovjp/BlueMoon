package vn.bluemoon.temporaryrecord.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.bluemoon.temporaryrecord.reference.ApartmentReferenceService;
import vn.bluemoon.temporaryrecord.reference.HouseholdReferenceService;
import vn.bluemoon.temporaryrecord.reference.PersonReferenceService;
import vn.bluemoon.temporaryrecord.dto.TemporaryAbsenceRegistrationRequest;
import vn.bluemoon.temporaryrecord.repository.TemporaryRecordRepository;

class TemporaryRecordServiceTest {
  private final TemporaryRecordRepository repository = mock(TemporaryRecordRepository.class);
  private final PersonReferenceService people = mock(PersonReferenceService.class);
  private final HouseholdReferenceService households = mock(HouseholdReferenceService.class);
  private final ApartmentReferenceService apartments = mock(ApartmentReferenceService.class);
  private final TemporaryRecordService service = new TemporaryRecordService(repository, people, households, apartments,
      Clock.fixed(Instant.parse("2026-11-19T17:30:00Z"), ZoneOffset.UTC));

  private TemporaryAbsenceRegistrationRequest request() {
    var request = new TemporaryAbsenceRegistrationRequest();
    request.personId = UUID.randomUUID(); request.householdId = UUID.randomUUID();
    request.startDate = LocalDate.of(2026, 11, 20); request.expectedEndDate = request.startDate.plusDays(2);
    request.destination = "Hà Nội"; request.reason = "Family visit";
    return request;
  }

  @Test
  void currentMembershipUsesBuildingDateInsteadOfUtcDate() {
    var request = request();
    when(people.lockExistingPerson(any())).thenReturn(true);
    when(households.lockExistingHousehold(any())).thenReturn(true);
    when(households.lockCurrentMembership(any(), any(), any())).thenReturn(true);
    service.registerAbsence(request);
    verify(households).lockCurrentMembership(request.householdId, request.personId, LocalDate.of(2026, 11, 20));
    verifyNoInteractions(apartments);
  }

  @Test
  void invalidDateOrderIsRejectedBeforeAnyPersistenceAccess() {
    var request = request(); request.expectedEndDate = request.startDate;
    assertThatThrownBy(() -> service.registerAbsence(request)).isInstanceOf(TemporaryRecordException.class)
        .extracting("code").isEqualTo("VALIDATION_FAILED");
    verifyNoInteractions(repository, people, households, apartments);
  }

  @Test
  void futureOrFormerMembershipAloneDoesNotAllowRegistration() {
    var request = request();
    when(people.lockExistingPerson(any())).thenReturn(true);
    when(households.lockExistingHousehold(any())).thenReturn(true);
    assertThatThrownBy(() -> service.registerAbsence(request)).isInstanceOf(TemporaryRecordException.class)
        .extracting("code").isEqualTo("VALIDATION_FAILED");
    verifyNoInteractions(repository, apartments);
  }
}
