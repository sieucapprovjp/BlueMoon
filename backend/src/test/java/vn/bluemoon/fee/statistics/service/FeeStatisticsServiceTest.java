package vn.bluemoon.fee.statistics.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.statistics.dto.ContributionStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsResponse;
import vn.bluemoon.fee.statistics.repository.FeeStatisticsRepository;
import vn.bluemoon.fee.statistics.repository.FeeStatisticsRepository.ContributionRow;
import vn.bluemoon.fee.statistics.repository.FeeStatisticsRepository.MandatoryRow;

@ExtendWith(MockitoExtension.class)
class FeeStatisticsServiceTest {
  private static final LocalDate JAN = LocalDate.of(2027, 1, 1);

  @Mock FeeStatisticsRepository repository;

  private FeeStatisticsService service() {
    return new FeeStatisticsService(repository);
  }

  @Test
  void derivesOutstandingAndRoundsTheRateHalfUpToFourDecimals() {
    when(repository.mandatory(null, null, null)).thenReturn(List.of(
        new MandatoryRow(JAN, FeeCode.SERVICE_FEE, 3, 300000, 100000),
        new MandatoryRow(JAN, FeeCode.MANAGEMENT_FEE, 3, 700000, 700000)));

    MandatoryFeeStatisticsResponse response = service().mandatoryFees(null, null, null);

    assertThat(response.items().get(0).outstanding()).isEqualTo(200000);
    assertThat(response.items().get(0).collectionRate()).isEqualByComparingTo("0.3333");
    assertThat(response.items().get(1).collectionRate()).isEqualByComparingTo("1.0000");
    assertThat(response.totals().amountDue()).isEqualTo(1000000);
    assertThat(response.totals().netCollected()).isEqualTo(800000);
    assertThat(response.totals().outstanding()).isEqualTo(200000);
    assertThat(response.totals().collectionRate()).isEqualByComparingTo("0.8000");
  }

  @Test
  void roundsMidpointRatesUp() {
    assertThat(FeeStatisticsService.rate(1, 32)).isEqualByComparingTo("0.0313");
    assertThat(FeeStatisticsService.rate(1, 16)).isEqualByComparingTo("0.0625");
    assertThat(FeeStatisticsService.rate(0, 100)).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(FeeStatisticsService.rate(10, 0)).isNull();
  }

  @Test
  void hasNoRateWhenNothingIsDue() {
    when(repository.mandatory(null, null, null)).thenReturn(List.of());

    MandatoryFeeStatisticsResponse response = service().mandatoryFees(null, null, null);

    assertThat(response.items()).isEmpty();
    assertThat(response.totals().collectionRate()).isNull();
    assertThat(response.totals().amountDue()).isZero();
  }

  @Test
  void rejectsBadRanges() {
    FeeStatisticsService service = service();
    assertThat(assertThrows(FeeException.class,
        () -> service.mandatoryFees(LocalDate.of(2027, 1, 15), null, null)).field())
        .isEqualTo("monthFrom");
    assertThat(assertThrows(FeeException.class,
        () -> service.mandatoryFees(null, LocalDate.of(2027, 1, 15), null)).field())
        .isEqualTo("monthTo");
    assertThat(assertThrows(FeeException.class,
        () -> service.mandatoryFees(LocalDate.of(2027, 3, 1), JAN, null)).field())
        .isEqualTo("monthFrom");
    assertThat(assertThrows(FeeException.class,
        () -> service.mandatoryFees(null, null, "PARKING_FEE")).field()).isEqualTo("feeCode");
    assertThat(assertThrows(FeeException.class,
        () -> service.contributions(LocalDate.of(2027, 2, 1), JAN, null)).field())
        .isEqualTo("paidFrom");
  }

  @Test
  void totalsContributionRows() {
    when(repository.contributions(null, null, null)).thenReturn(List.of(
        new ContributionRow(UUID.randomUUID(), "A", "ACTIVE", 1000000L, 2, 300000),
        new ContributionRow(UUID.randomUUID(), "B", "CLOSED", null, 0, 0)));

    ContributionStatisticsResponse response = service().contributions(null, null, null);

    assertThat(response.items()).hasSize(2);
    assertThat(response.totalNetAmount()).isEqualTo(300000);
    assertThat(response.totalReceiptCount()).isEqualTo(2);
  }
}
