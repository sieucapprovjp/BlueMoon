package vn.bluemoon.fee.utility.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.fee.billing.MandatoryChargeLifecycleStatus;
import vn.bluemoon.fee.billing.dto.ChargeVoidRequest;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.utility.UtilityType;
import vn.bluemoon.fee.utility.dto.UtilityNoticeCreateRequest;
import vn.bluemoon.fee.utility.dto.UtilityNoticeResponse;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.ApartmentSubject;
import vn.bluemoon.fee.utility.repository.UtilityNoticeRepository.LockedNotice;

@ExtendWith(MockitoExtension.class)
class UtilityNoticeServiceTest {
  private static final Instant NOW = Instant.parse("2027-05-10T03:00:00Z");
  private static final LocalDate TODAY = LocalDate.of(2027, 5, 10);
  private static final LocalDate MONTH = LocalDate.of(2027, 4, 1);
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID APARTMENT = UUID.randomUUID();
  private static final UUID OWNER = UUID.randomUUID();
  private static final UUID NOTICE = UUID.randomUUID();
  private static final UUID CHARGE = UUID.randomUUID();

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

  private UtilityNoticeCreateRequest request(String type) {
    UtilityNoticeCreateRequest request = new UtilityNoticeCreateRequest();
    request.setApartmentId(APARTMENT);
    request.setUtilityType(type);
    request.setServiceMonth(MONTH);
    request.setProvider("  EVN HCMC ");
    request.setAmountVnd(900_000L);
    request.setDueDate(MONTH.plusDays(20));
    return request;
  }

  private FeeException thrown(Runnable action) {
    return assertThrows(FeeException.class, action::run);
  }

  private UtilityNoticeResponse stored() {
    return new UtilityNoticeResponse(NOTICE, APARTMENT, "A-101", UtilityType.ELECTRICITY, MONTH, "EVN HCMC",
        null, 900_000, MONTH.plusDays(20), null, null, MandatoryChargeLifecycleStatus.ACTIVE, null, CHARGE,
        null, null, Instant.EPOCH);
  }

  private void apartmentWithOwner() {
    when(notices.apartmentOn(APARTMENT, TODAY)).thenReturn(Optional.of(new ApartmentSubject(APARTMENT, "A-101", false, OWNER)));
  }

  @Test
  void postsANoticeAndItsOwnerSnapshotChargeInOneTransaction() {
    apartmentWithOwner();
    when(notices.activeDuplicateExists(APARTMENT, UtilityType.ELECTRICITY, MONTH, "EVN HCMC")).thenReturn(false);
    when(notices.insertNotice(eq(APARTMENT), eq(UtilityType.ELECTRICITY), eq(MONTH), eq("EVN HCMC"), eq(null),
        eq(900_000L), eq(MONTH.plusDays(20)), eq(null), eq(null), eq(null), eq(ACTOR))).thenReturn(NOTICE);
    when(notices.findById(NOTICE)).thenReturn(Optional.of(stored()));

    UtilityNoticeResponse response = service().create(request("ELECTRICITY"));

    assertThat(response.chargeId()).isEqualTo(CHARGE);
    verify(notices).insertCharge(NOTICE, APARTMENT, OWNER, 900_000L, ACTOR);
  }

  @Test
  void storesReadingsWithThreeDecimalsForMeteredUtilities() {
    apartmentWithOwner();
    when(notices.insertNotice(any(), any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyLong(), any(),
        any(), any(), any(), any())).thenReturn(NOTICE);
    when(notices.findById(NOTICE)).thenReturn(Optional.of(stored()));
    UtilityNoticeCreateRequest request = request("WATER");
    request.setReadingFrom(new BigDecimal("10.5"));
    request.setReadingTo(new BigDecimal("12"));

    service().create(request);

    verify(notices).insertNotice(any(), eq(UtilityType.WATER), any(), any(), any(),
        org.mockito.ArgumentMatchers.anyLong(), any(), eq(new BigDecimal("10.500")), eq(new BigDecimal("12.000")),
        any(), any());
  }

  @Test
  void validatesReadingsByUtilityType() {
    UtilityNoticeCreateRequest internet = request("INTERNET");
    internet.setReadingFrom(BigDecimal.ONE);
    internet.setReadingTo(BigDecimal.TEN);
    assertThat(thrown(() -> service().create(internet)).field()).isEqualTo("readingFrom");

    UtilityNoticeCreateRequest half = request("WATER");
    half.setReadingFrom(BigDecimal.ONE);
    assertThat(thrown(() -> service().create(half)).field()).isEqualTo("readingTo");

    UtilityNoticeCreateRequest backwards = request("ELECTRICITY");
    backwards.setReadingFrom(BigDecimal.TEN);
    backwards.setReadingTo(BigDecimal.ONE);
    assertThat(thrown(() -> service().create(backwards)).field()).isEqualTo("readingTo");

    UtilityNoticeCreateRequest negative = request("ELECTRICITY");
    negative.setReadingFrom(new BigDecimal("-1"));
    negative.setReadingTo(BigDecimal.ONE);
    assertThat(thrown(() -> service().create(negative)).field()).isEqualTo("readingFrom");

    UtilityNoticeCreateRequest precise = request("ELECTRICITY");
    precise.setReadingFrom(new BigDecimal("1.2345"));
    precise.setReadingTo(BigDecimal.TEN);
    assertThat(thrown(() -> service().create(precise)).field()).isEqualTo("readingFrom");
    verify(notices, never()).insertNotice(any(), any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyLong(),
        any(), any(), any(), any(), any());
  }

  @Test
  void validatesTheMonthDueDateTypeAndProvider() {
    UtilityNoticeCreateRequest midMonth = request("WATER");
    midMonth.setServiceMonth(MONTH.plusDays(5));
    assertThat(thrown(() -> service().create(midMonth)).field()).isEqualTo("serviceMonth");

    UtilityNoticeCreateRequest early = request("WATER");
    early.setDueDate(MONTH.minusDays(1));
    assertThat(thrown(() -> service().create(early)).field()).isEqualTo("dueDate");

    assertThat(thrown(() -> service().create(request("GAS"))).field()).isEqualTo("utilityType");

    UtilityNoticeCreateRequest blank = request("WATER");
    blank.setProvider("   ");
    assertThat(thrown(() -> service().create(blank)).field()).isEqualTo("provider");
  }

  @Test
  void blocksUnknownRetiredOwnerlessAndDuplicateApartments() {
    when(notices.apartmentOn(APARTMENT, TODAY)).thenReturn(Optional.empty());
    assertThat(thrown(() -> service().create(request("WATER"))).field()).isEqualTo("apartmentId");

    when(notices.apartmentOn(APARTMENT, TODAY)).thenReturn(Optional.of(new ApartmentSubject(APARTMENT, "A-101", true, OWNER)));
    assertThat(thrown(() -> service().create(request("WATER"))).field()).isEqualTo("apartmentId");

    when(notices.apartmentOn(APARTMENT, TODAY)).thenReturn(Optional.of(new ApartmentSubject(APARTMENT, "A-101", false, null)));
    FeeException ownerless = thrown(() -> service().create(request("WATER")));
    assertThat(ownerless.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(ownerless.code()).isEqualTo("APARTMENT_WITHOUT_OWNER");

    apartmentWithOwner();
    when(notices.activeDuplicateExists(APARTMENT, UtilityType.WATER, MONTH, "EVN HCMC")).thenReturn(true);
    FeeException duplicate = thrown(() -> service().create(request("WATER")));
    assertThat(duplicate.code()).isEqualTo("UTILITY_NOTICE_DUPLICATE");
    verify(notices, never()).insertCharge(any(), any(), any(), org.mockito.ArgumentMatchers.anyLong(), any());
  }

  @Test
  void replacementMustTargetAVoidedNoticeWithTheSameIdentity() {
    apartmentWithOwner();
    UtilityNoticeCreateRequest replacement = request("ELECTRICITY");
    replacement.setReplacesNoticeId(NOTICE);

    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(new LockedNotice(NOTICE, APARTMENT,
        UtilityType.ELECTRICITY, MONTH, "EVN HCMC", MandatoryChargeLifecycleStatus.ACTIVE, CHARGE)));
    assertThat(thrown(() -> service().create(replacement)).code()).isEqualTo("NOTICE_NOT_VOID");

    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(new LockedNotice(NOTICE, APARTMENT,
        UtilityType.WATER, MONTH, "EVN HCMC", MandatoryChargeLifecycleStatus.VOID, CHARGE)));
    when(notices.hasReplacement(NOTICE)).thenReturn(false);
    assertThat(thrown(() -> service().create(replacement)).field()).isEqualTo("replacesNoticeId");

    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(new LockedNotice(NOTICE, APARTMENT,
        UtilityType.ELECTRICITY, MONTH, "evn hcmc", MandatoryChargeLifecycleStatus.VOID, CHARGE)));
    when(notices.hasReplacement(NOTICE)).thenReturn(true);
    assertThat(thrown(() -> service().create(replacement)).code()).isEqualTo("NOTICE_ALREADY_REPLACED");
  }

  @Test
  void voidRequiresAReasonAnActiveNoticeAndNoEffectiveReceipt() {
    ChargeVoidRequest blank = new ChargeVoidRequest();
    blank.setReason("  ");
    assertThat(thrown(() -> service().voidNotice(NOTICE, blank)).field()).isEqualTo("reason");

    ChargeVoidRequest request = new ChargeVoidRequest();
    request.setReason("Provider reissued");
    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(new LockedNotice(NOTICE, APARTMENT,
        UtilityType.ELECTRICITY, MONTH, "EVN", MandatoryChargeLifecycleStatus.VOID, CHARGE)));
    assertThat(thrown(() -> service().voidNotice(NOTICE, request)).code()).isEqualTo("CHARGE_ALREADY_VOID");

    when(notices.lockNotice(NOTICE)).thenReturn(Optional.of(new LockedNotice(NOTICE, APARTMENT,
        UtilityType.ELECTRICITY, MONTH, "EVN", MandatoryChargeLifecycleStatus.ACTIVE, CHARGE)));
    when(notices.hasEffectiveAllocation(CHARGE)).thenReturn(true);
    assertThat(thrown(() -> service().voidNotice(NOTICE, request)).code()).isEqualTo("CHARGE_HAS_EFFECTIVE_ALLOCATION");
    verify(notices, never()).voidNoticeAndCharge(any(), any(), any(), any());

    when(notices.hasEffectiveAllocation(CHARGE)).thenReturn(false);
    when(notices.findById(NOTICE)).thenReturn(Optional.of(stored()));
    service().voidNotice(NOTICE, request);
    verify(notices).voidNoticeAndCharge(NOTICE, CHARGE, "Provider reissued", ACTOR);
  }

  @Test
  void writesRequireAnAuthenticatedActor() {
    SecurityContextHolder.clearContext();
    assertThat(thrown(() -> service().create(request("WATER"))).status()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
