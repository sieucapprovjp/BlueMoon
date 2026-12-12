package vn.bluemoon.fee.campaign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import vn.bluemoon.fee.campaign.dto.CampaignRequest;
import vn.bluemoon.fee.campaign.dto.CampaignResponse;
import vn.bluemoon.fee.campaign.repository.CampaignRepository;
import vn.bluemoon.fee.campaign.service.CampaignService;
import vn.bluemoon.fee.common.FeeException;

@ExtendWith(MockitoExtension.class)
class CampaignServiceTest {
  @Mock CampaignRepository repository;
  @InjectMocks CampaignService service;

  private CampaignRequest request() {
    CampaignRequest request = new CampaignRequest();
    request.setName("  Quỹ vì người nghèo  ");
    request.setDescription("  Ủng hộ  ");
    request.setStartDate(LocalDate.of(2027, 1, 1));
    request.setEndDate(LocalDate.of(2027, 3, 31));
    request.setTargetAmount(50000000L);
    request.setSuggestedAmount(100000L);
    return request;
  }

  private CampaignResponse response(UUID id, CampaignStatus status) {
    return new CampaignResponse(id, "Quỹ vì người nghèo", "Ủng hộ",
        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 31), 50000000L, 100000L, status,
        Instant.EPOCH, Instant.EPOCH);
  }

  @Test
  void validatesCampaignFields() {
    for (CampaignRequest invalid : List.of(
        withName("   "),
        withDates(LocalDate.of(2027, 3, 31), LocalDate.of(2027, 1, 1)),
        withTarget(0L),
        withSuggested(-1L))) {
      assertThrows(FeeException.class, () -> service.create(invalid));
    }
    verify(repository, never()).insert(any(), any(), any(), any(), any(), any());
  }

  @Test
  void createsADraftWithTrimmedText() {
    UUID id = UUID.randomUUID();
    when(repository.insert(eq("Quỹ vì người nghèo"), eq("Ủng hộ"),
        eq(LocalDate.of(2027, 1, 1)), eq(LocalDate.of(2027, 3, 31)), eq(50000000L), eq(100000L)))
        .thenReturn(id);
    when(repository.findById(id)).thenReturn(Optional.of(response(id, CampaignStatus.DRAFT)));

    var created = service.create(request());

    assertThat(created.status()).isEqualTo(CampaignStatus.DRAFT);
  }

  @Test
  void onlyADraftCanBeReplaced() {
    UUID id = UUID.randomUUID();
    when(repository.lockStatus(id)).thenReturn(Optional.of(CampaignStatus.ACTIVE));

    var ex = assertThrows(FeeException.class, () -> service.update(id, request()));
    assertThat(ex.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(ex.code()).isEqualTo("CAMPAIGN_STATE_CONFLICT");
    verify(repository, never()).update(any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  void enforcesTheLifecycleTransitions() {
    UUID draft = UUID.randomUUID();
    when(repository.lockStatus(draft)).thenReturn(Optional.of(CampaignStatus.DRAFT));
    assertThrows(FeeException.class, () -> service.close(draft));

    UUID active = UUID.randomUUID();
    when(repository.lockStatus(active)).thenReturn(Optional.of(CampaignStatus.ACTIVE));
    assertThrows(FeeException.class, () -> service.activate(active));

    UUID closed = UUID.randomUUID();
    when(repository.lockStatus(closed)).thenReturn(Optional.of(CampaignStatus.CLOSED));
    assertThrows(FeeException.class, () -> service.cancel(closed));
  }

  @Test
  void cancellationIsBlockedByANonReversedReceipt() {
    UUID active = UUID.randomUUID();
    when(repository.lockStatus(active)).thenReturn(Optional.of(CampaignStatus.ACTIVE));
    when(repository.hasNonReversedReceipt(active)).thenReturn(true);

    var ex = assertThrows(FeeException.class, () -> service.cancel(active));
    assertThat(ex.code()).isEqualTo("CAMPAIGN_HAS_CONTRIBUTIONS");
    verify(repository, never()).updateStatus(any(), any());
  }

  @Test
  void activatesClosesAndCancelsValidTransitions() {
    UUID draft = UUID.randomUUID();
    when(repository.lockStatus(draft)).thenReturn(Optional.of(CampaignStatus.DRAFT));
    when(repository.findById(draft)).thenReturn(Optional.of(response(draft, CampaignStatus.ACTIVE)));
    assertThat(service.activate(draft).status()).isEqualTo(CampaignStatus.ACTIVE);

    UUID active = UUID.randomUUID();
    when(repository.lockStatus(active)).thenReturn(Optional.of(CampaignStatus.ACTIVE));
    when(repository.findById(active)).thenReturn(Optional.of(response(active, CampaignStatus.CLOSED)));
    assertThat(service.close(active).status()).isEqualTo(CampaignStatus.CLOSED);

    UUID cancelling = UUID.randomUUID();
    when(repository.lockStatus(cancelling)).thenReturn(Optional.of(CampaignStatus.DRAFT));
    when(repository.hasNonReversedReceipt(cancelling)).thenReturn(false);
    when(repository.findById(cancelling)).thenReturn(Optional.of(response(cancelling, CampaignStatus.CANCELLED)));
    assertThat(service.cancel(cancelling).status()).isEqualTo(CampaignStatus.CANCELLED);
  }

  @Test
  void validatesListQueryAndUsesTheDefaultSort() {
    when(repository.count(null, null, null, null)).thenReturn(0L);
    when(repository.findAll(eq(null), eq(null), eq(null), eq(null), any(), anyInt(), anyLong()))
        .thenReturn(List.of());

    service.list(null, null, null, null, PageRequest.of(0, 20));
    verify(repository).findAll(eq(null), eq(null), eq(null), eq(null),
        eq(Sort.by(Sort.Order.desc("startDate"))), eq(20), eq(0L));

    assertThrows(FeeException.class,
        () -> service.list(null, "OPEN", null, null, PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service.list(null, null, LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 1),
            PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service.list(null, null, null, null, PageRequest.of(0, 20, Sort.by("targetAmount"))));
  }

  private CampaignRequest withName(String name) {
    CampaignRequest request = request();
    request.setName(name);
    return request;
  }

  private CampaignRequest withDates(LocalDate start, LocalDate end) {
    CampaignRequest request = request();
    request.setStartDate(start);
    request.setEndDate(end);
    return request;
  }

  private CampaignRequest withTarget(Long amount) {
    CampaignRequest request = request();
    request.setTargetAmount(amount);
    return request;
  }

  private CampaignRequest withSuggested(Long amount) {
    CampaignRequest request = request();
    request.setSuggestedAmount(amount);
    return request;
  }
}
