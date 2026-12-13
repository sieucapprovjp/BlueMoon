package vn.bluemoon.fee.collection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.bluemoon.common.security.AuthenticatedAccount;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;
import vn.bluemoon.fee.collection.dto.ContributionReceiptCreateRequest;
import vn.bluemoon.fee.collection.dto.ContributionReceiptResponse;
import vn.bluemoon.fee.collection.reference.CollectionReferenceRepository;
import vn.bluemoon.fee.collection.reference.ContributionReference;
import vn.bluemoon.fee.collection.repository.ContributionReceiptRepository;
import vn.bluemoon.fee.common.FeeException;

@ExtendWith(MockitoExtension.class)
class ContributionReceiptServiceTest {
  private static final Instant NOW = Instant.parse("2027-01-10T03:00:00Z");
  private static final UUID ACTOR = UUID.randomUUID();
  private static final UUID CAMPAIGN = UUID.randomUUID();
  private static final UUID HOUSEHOLD = UUID.randomUUID();
  private static final UUID OCCUPANCY = UUID.randomUUID();

  @Mock ContributionReceiptRepository repository;
  @Mock CollectionReferenceRepository reference;

  private ContributionReceiptService service() {
    return new ContributionReceiptService(repository, reference, Clock.fixed(NOW, ZoneOffset.UTC));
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

  private ContributionReceiptCreateRequest request() {
    ContributionReceiptCreateRequest request = new ContributionReceiptCreateRequest();
    request.setCampaignId(CAMPAIGN);
    request.setHouseholdId(HOUSEHOLD);
    request.setAmount(200000L);
    request.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
    request.setPayerName("Trần Thị Bình");
    return request;
  }

  private void campaign(String status, LocalDate start, LocalDate end) {
    when(reference.lockCampaignShared(CAMPAIGN)).thenReturn(Optional.of(
        new ContributionReference.Campaign(CAMPAIGN, "Quỹ khuyến học", status, start, end)));
  }

  private FeeException thrown(ContributionReceiptCreateRequest request) {
    return assertThrows(FeeException.class, () -> service().create(request));
  }

  @Test
  void recordsReceiptAgainstTheOccupancyCoveringThePaymentDate() {
    UUID id = UUID.randomUUID();
    campaign("ACTIVE", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31));
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
    when(reference.occupancyOn(HOUSEHOLD, LocalDate.of(2027, 1, 10))).thenReturn(Optional.of(
        new ContributionReference.Occupancy(OCCUPANCY, UUID.randomUUID(), "A-0101")));
    when(repository.insert(eq(CAMPAIGN), eq(OCCUPANCY), eq(200000L), eq(NOW),
        eq(PaymentMethod.BANK_TRANSFER), eq(null), eq("Trần Thị Bình"), eq(null), eq(ACTOR),
        eq(null))).thenReturn(id);
    when(repository.findById(id)).thenReturn(Optional.of(new ContributionReceiptResponse(id,
        "CON-0000000001", CAMPAIGN, "Quỹ khuyến học", HOUSEHOLD, OCCUPANCY, UUID.randomUUID(),
        "A-0101", 200000, NOW, PaymentMethod.BANK_TRANSFER, null, "Trần Thị Bình", null, ACTOR,
        null, ReceiptStatus.EFFECTIVE, null, NOW)));

    assertThat(service().create(request()).id()).isEqualTo(id);
  }

  @Test
  void usesTheBuildingDateNotTheUtcDateForCampaignAndOccupancy() {
    // 18:30Z on 2027-01-31 is already 2027-02-01 in Asia/Ho_Chi_Minh (UTC+7).
    ContributionReceiptService later = new ContributionReceiptService(repository, reference,
        Clock.fixed(Instant.parse("2027-02-05T00:00:00Z"), ZoneOffset.UTC));
    ContributionReceiptCreateRequest lateEvening = request();
    lateEvening.setPaidAt(Instant.parse("2027-01-31T18:30:00Z"));
    campaign("ACTIVE", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31));
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);

    FeeException outside = assertThrows(FeeException.class, () -> later.create(lateEvening));

    assertThat(outside.code()).isEqualTo("CONTRIBUTION_OUTSIDE_CAMPAIGN_PERIOD");
    assertThat(outside.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void rejectsInactiveCampaignWithConflict() {
    for (String status : List.of("DRAFT", "CLOSED", "CANCELLED")) {
      campaign(status, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31));
      when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
      FeeException inactive = thrown(request());
      assertThat(inactive.status()).isEqualTo(HttpStatus.CONFLICT);
      assertThat(inactive.code()).isEqualTo("CAMPAIGN_NOT_ACTIVE");
    }
    verify(repository, never()).insert(any(), any(), anyLong(), any(), any(), any(), any(), any(),
        any(), any());
  }

  @Test
  void rejectsPaymentOutsideTheCampaignDates() {
    campaign("ACTIVE", LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28));
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);

    assertThat(thrown(request()).code()).isEqualTo("CONTRIBUTION_OUTSIDE_CAMPAIGN_PERIOD");
  }

  @Test
  void rejectsHouseholdWithoutOccupancyOnThePaymentDate() {
    campaign("ACTIVE", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31));
    when(reference.householdExists(HOUSEHOLD)).thenReturn(true);
    when(reference.occupancyOn(any(), any())).thenReturn(Optional.empty());

    FeeException none = thrown(request());

    assertThat(none.code()).isEqualTo("CONTRIBUTION_OUTSIDE_OCCUPANCY");
    assertThat(none.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @Test
  void rejectsUnknownCampaignHouseholdAndPayer() {
    when(reference.lockCampaignShared(CAMPAIGN)).thenReturn(Optional.empty());
    assertThat(thrown(request()).field()).isEqualTo("campaignId");

    campaign("ACTIVE", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31));
    when(reference.householdExists(HOUSEHOLD)).thenReturn(false);
    assertThat(thrown(request()).field()).isEqualTo("householdId");

    ContributionReceiptCreateRequest payer = request();
    payer.setPayerPersonId(UUID.randomUUID());
    when(reference.personExists(payer.getPayerPersonId())).thenReturn(false);
    assertThat(thrown(payer).field()).isEqualTo("payerPersonId");
  }

  @Test
  void rejectsFutureDateAndAnonymousCaller() {
    ContributionReceiptCreateRequest future = request();
    future.setPaidAt(NOW.plusSeconds(3600));
    assertThat(thrown(future).field()).isEqualTo("paidAt");

    SecurityContextHolder.clearContext();
    assertThat(thrown(request()).status()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
