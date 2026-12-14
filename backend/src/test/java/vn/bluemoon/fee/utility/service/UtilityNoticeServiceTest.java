package vn.bluemoon.fee.utility.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.utility.dto.UtilityNoticeCreateRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeReplaceRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeResponse;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.ApartmentSubject;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.Key;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.LockedNotice;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.Payload;

@ExtendWith(MockitoExtension.class)
class UtilityNoticeServiceTest {
  private static final Instant NOW = Instant.parse("2027-05-10T03:00:00Z");
  private static final LocalDate TODAY = LocalDate.of(2027, 5, 10);
  private static final LocalDate MONTH = LocalDate.of(2027, 4, 1);
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID APARTMENT = UUID.randomUUID();
  private static final UUID OWNER = UUID.randomUUID();
  private static final UUID NOTICE = UUID.randomUUID();
  private static final UUID OTHER = UUID.randomUUID();
  private static final UUID CHARGE = UUID.randomUUID();
  private static final Key KEY = new Key(APARTMENT, UtilityType.ELECTRICITY, MONTH, "EVN HCMC");
  private static final Payload PAYLOAD = new Payload(null, 900_000L, 100L, 250L);

  @Mock UtilityNoticeRepository notices;

  private UtilityNoticeService service() {
    return new UtilityNoticeService(notices, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @BeforeEach
  void signIn() {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
        new AuthenticatedAccount(ACTOR, "STAFF", UUID.randomUUID()), null, List.of()));
  }

  @AfterEach
  void signOut() {
    SecurityContextHolder.clearContext();
  }

  private UtilityNoticeCreateRequest request(String type, Long from, Long to) {
    UtilityNoticeCreateRequest request = new UtilityNoticeCreateRequest();
    fill(request, type, from, to);
    return request;
  }

  private void fill(UtilityNoticeCreateRequest request, String type, Long from, Long to) {
    request.setApartmentId(APARTMENT);
    request.setUtilityType(type);
    request.setServiceMonth(MONTH);
    request.setProvider("  EVN HCMC ");
    request.setAmount(900_000L);
    request.setReadingFrom(from);
    request.setReadingTo(to);
  }

  private UtilityNoticeReplaceRequest replacement(String reason) {
    UtilityNoticeReplaceRequest request = new UtilityNoticeReplaceRequest();
    fill(request, "ELECTRICITY", 100L, 250L);
    request.setReason(reason);
    return request;
  }

  private FeeException thrown(Runnable action) {
    return assertThrows(FeeException.class, action::run);
  }

  private UtilityNoticeResponse stored(UUID id) {
    return new UtilityNoticeResponse(id, APARTMENT, "A-101", OWNER, UtilityType.ELECTRICITY, MONTH, "EVN HCMC",
        null, 900_000, 100L, 250L, MandatoryChargeLifecycleStatus.ACTIVE, CHARGE, null, null, Instant.EPOCH);
  }

  private void apartmentWithOwner() {
    when(notices.apartmentOn(APARTMENT, TODAY))
        .thenReturn(Optional.of(new ApartmentSubject(APARTMENT, "A-101", false, OWNER)));
  }

  private LockedNotice locked(MandatoryChargeLifecycleStatus status) {
    return new LockedNotice(NOTICE, APARTMENT, UtilityType.ELECTRICITY, MONTH, "EVN HCMC", status, CHARGE);
  }

  @Test
  void postsANoticeAndItsOwnerSnapshotChargeWithTheExactAmount() {
    apartmentWithOwner();
    when(notices.findActiveId(KEY)).thenReturn(Optional.empty());
    when(notices.anyExists(KEY)).thenReturn(false);
    when(notices.insertNotice(KEY, PAYLOAD, null, ACTOR)).thenReturn(NOTICE);
    when(notices.findById(NOTICE)).thenReturn(Optional.of(stored(NOTICE)));

    UtilityNoticeService.Posting posting = service().create(request("ELECTRICITY", 100L, 250L));

    assertThat(posting.created()).isTrue();
    verify(notices).insertCharge(NOTICE, KEY, OWNER, 900_000L, null, ACTOR);
  }

  @Test
  void anIdenticalRetryReturnsTheActiveNoticeWithoutPostingAgain() {
    apartmentWithOwner();
    when(notices.findActiveId(KEY)).thenReturn(Optional.of(OTHER));
    when(notices.payloadOf(OTHER)).thenReturn(PAYLOAD);
    when(notices.findById(OTHER)).thenReturn(Optional.of(stored(OTHER)));

    UtilityNoticeService.Posting posting = service().create(request("ELECTRICITY", 100L, 250L));

    assertThat(posting.created()).isFalse();
    verify(notices, never()).insertNotice(any(), any(), any(), any());
  }

  @Test
  void aDifferentPayloadOrVoidedHistoryIsADuplicateConflict() {
    apartmentWithOwner();
    when(notices.findActiveId(KEY)).thenReturn(Optional.of(OTHER));
    when(notices.payloadOf(OTHER)).thenReturn(new Payload(null, 1L, 100L, 250L));
    FeeException different = thrown(() -> service().create(request("ELECTRICITY", 100L, 250L)));
    assertThat(different.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(different.code()).isEqualTo("UTILITY_NOTICE_DUPLICATE");

    when(notices.findActiveId(KEY)).thenReturn(Optional.empty());
    when(notices.anyExists(KEY)).thenReturn(true);
    assertThat(thrown(() -> service().create(request("ELECTRICITY", 100L, 250L))).code())
        .isEqualTo("UTILITY_NOTICE_DUPLICATE");
  }

  @Test
  void aRaceLostToTheUniqueIndexIsADuplicate() {
    apartmentWithOwner();
    when(notices.findActiveId(KEY)).thenReturn(Optional.empty());
    when(notices.anyExists(KEY)).thenReturn(false);
    when(notices.insertNotice(KEY, PAYLOAD, null, ACTOR)).thenThrow(new DuplicateKeyException("uq"));

    assertThat(thrown(() -> service().create(request("ELECTRICITY", 100L, 250L))).code())
        .isEqualTo("UTILITY_NOTICE_DUPLICATE");
  }

  @Test
  void readingsAreRequiredForMeteredUtilitiesAndForbiddenForInternet() {
    assertThat(thrown(() -> service().create(request("ELECTRICITY", null, null))).field()).isEqualTo("readingFrom");
    assertThat(thrown(() -> service().create(request("WATER", 100L, null))).status())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(thrown(() -> service().create(request("WATER", 200L, 100L))).field()).isEqualTo("readingTo");
    assertThat(thrown(() -> service().create(request("INTERNET", 1L, 2L))).field()).isEqualTo("readingFrom");
    verify(notices, never()).insertNotice(any(), any(), any(), any());
  }

  @Test
  void internetNoticesPostWithoutReadings() {
    UtilityNoticeCreateRequest request = request("INTERNET", null, null);
    Key key = new Key(APARTMENT, UtilityType.INTERNET, MONTH, "EVN HCMC");
    apartmentWithOwner();
    when(notices.findActiveId(key)).thenReturn(Optional.empty());
    when(notices.insertNotice(key, new Payload(null, 900_000L, null, null), null, ACTOR)).thenReturn(NOTICE);
    when(notices.findById(NOTICE)).thenReturn(Optional.of(stored(NOTICE)));

    assertThat(service().create(request).created()).isTrue();
  }

  @Test
  void rejectsBadFieldsAndUnpostableApartments() {
    UtilityNoticeCreateRequest zero = request("ELECTRICITY", 1L, 2L);
    zero.setAmount(0L);
    assertThat(thrown(() -> service().create(zero)).field()).isEqualTo("amount");
    UtilityNoticeCreateRequest midMonth = request("ELECTRICITY", 1L, 2L);
    midMonth.setServiceMonth(MONTH.plusDays(1));
    assertThat(thrown(() -> service().create(midMonth)).field()).isEqualTo("serviceMonth");

    when(notices.apartmentOn(APARTMENT, TODAY)).thenReturn(Optional.empty());
    assertThat(thrown(() -> service().create(request("ELECTRICITY", 1L, 2L))).status())
        .isEqualTo(HttpStatus.NOT_FOUND);
    when(notices.apartmentOn(APARTMENT, TODAY))
        .thenReturn(Optional.of(new ApartmentSubject(APARTMENT, "A-101", true, OWNER)));
    assertThat(thrown(() -> service().create(request("ELECTRICITY", 1L, 2L))).status())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    when(notices.apartmentOn(APARTMENT, TODAY))
        .thenReturn(Optional.of(new ApartmentSubject(APARTMENT, "A-101", false, null)));
    assertThat(thrown(() -> service().create(request("ELECTRICITY", 1L, 2L))).code())
        .isEqualTo("APARTMENT_WITHOUT_OWNER");
  }

  @Test
  void voidingNeedsAnActiveNoticeWithoutAllocations() {
    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.ACTIVE)));
    when(notices.hasEffectiveAllocation(CHARGE)).thenReturn(true);
    FeeException allocated = thrown(() -> service().voidNotice(NOTICE, "typo"));
    assertThat(allocated.code()).isEqualTo("UTILITY_NOTICE_STATE_CONFLICT");

    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.VOID)));
    assertThat(thrown(() -> service().voidNotice(NOTICE, "typo")).status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(thrown(() -> service().voidNotice(NOTICE, " ")).status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    verify(notices, never()).voidNoticeAndCharge(any(), any(), any(), any());
  }

  @Test
  void replacingAnActiveNoticeVoidsItAndPostsTheLinkedReplacement() {
    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.ACTIVE)));
    when(notices.findReplacementId(NOTICE)).thenReturn(Optional.empty());
    when(notices.hasEffectiveAllocation(CHARGE)).thenReturn(false);
    apartmentWithOwner();
    when(notices.insertNotice(KEY, PAYLOAD, NOTICE, ACTOR)).thenReturn(OTHER);
    when(notices.findById(OTHER)).thenReturn(Optional.of(stored(OTHER)));

    UtilityNoticeService.Posting posting = service().replace(NOTICE, replacement(" typo "));

    assertThat(posting.created()).isTrue();
    verify(notices).voidNoticeAndCharge(NOTICE, CHARGE, "typo", ACTOR);
    verify(notices).insertCharge(OTHER, KEY, OWNER, 900_000L, CHARGE, ACTOR);
  }

  @Test
  void aRepeatedReplacementIsIdempotentOnlyForTheSamePayload() {
    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.VOID)));
    when(notices.findReplacementId(NOTICE)).thenReturn(Optional.of(OTHER));
    when(notices.payloadOf(OTHER)).thenReturn(PAYLOAD);
    when(notices.findById(OTHER)).thenReturn(Optional.of(stored(OTHER)));

    assertThat(service().replace(NOTICE, replacement("again")).created()).isFalse();

    when(notices.payloadOf(OTHER)).thenReturn(new Payload(null, 5L, 100L, 250L));
    FeeException different = thrown(() -> service().replace(NOTICE, replacement("again")));
    assertThat(different.code()).isEqualTo("UTILITY_NOTICE_STATE_CONFLICT");
  }

  @Test
  void aReplacementMustKeepTheBusinessKeyAndAnAllocatedNoticeCannotBeReplaced() {
    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(
        new LockedNotice(NOTICE, APARTMENT, UtilityType.WATER, MONTH, "EVN HCMC",
            MandatoryChargeLifecycleStatus.ACTIVE, CHARGE)));
    assertThat(thrown(() -> service().replace(NOTICE, replacement("x"))).status())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(locked(MandatoryChargeLifecycleStatus.ACTIVE)));
    when(notices.findReplacementId(NOTICE)).thenReturn(Optional.empty());
    when(notices.hasEffectiveAllocation(CHARGE)).thenReturn(true);
    assertThat(thrown(() -> service().replace(NOTICE, replacement("x"))).code())
        .isEqualTo("UTILITY_NOTICE_STATE_CONFLICT");
    verify(notices, never()).voidNoticeAndCharge(any(), any(), any(), any());
    verify(notices, never()).insertCharge(any(), any(), any(), eq(900_000L), any(), any());
  }

  @Test
  void aReplacementNeedsAReason() {
    UtilityNoticeReplaceRequest request = replacement("  ");
    FeeException failure = thrown(() -> service().replace(NOTICE, request));
    assertThat(failure.field()).isEqualTo("reason");
  }
}
