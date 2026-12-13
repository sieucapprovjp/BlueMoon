package vn.bluemoon.fee.rate.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.rate.dto.FeeRateRequest;
import vn.bluemoon.fee.rate.dto.FeeRateResponse;
import vn.bluemoon.fee.rate.repository.FeeRateRepository;

class OperatingRateInitializerTest {
  private static final LocalDate FROM = LocalDate.of(2027, 1, 1);
  private final FeeRateRepository repository = mock(FeeRateRepository.class);

  @Test
  void entersBothRatesThroughTheValidatingServiceWhenNoneExist() {
    UUID id = UUID.randomUUID();
    List<String> inserted = new ArrayList<>();
    when(repository.count(any(), eq(null))).thenReturn(0L);
    when(repository.insert(any(), any(Long.class), any(), eq(null))).thenAnswer(call -> {
      inserted.add(call.getArgument(0) + "=" + call.getArgument(1));
      return id;
    });
    when(repository.findById(id)).thenReturn(Optional.of(mock(FeeRateResponse.class)));

    int created = initializer(true, 5000, 7000).initialize();

    assertThat(created).isEqualTo(2);
    assertThat(inserted).containsExactly("SERVICE_FEE=5000", "MANAGEMENT_FEE=7000");
  }

  @Test
  void leavesAFeeCodeAloneWhenItAlreadyHasAnyRate() {
    when(repository.count(FeeCode.SERVICE_FEE, null)).thenReturn(3L);
    when(repository.count(FeeCode.MANAGEMENT_FEE, null)).thenReturn(1L);

    assertThat(initializer(true, 5000, 7000).initialize()).isZero();

    verify(repository, never()).insert(any(), any(Long.class), any(), any());
  }

  @Test
  void doesNothingUnlessEnabled() {
    initializer(false, 5000, 7000).onApplicationReady();

    verify(repository, never()).count(any(), any());
  }

  @Test
  void theApprovedDefaultsSatisfyTheFrd003Limits() {
    FeeRateService service = new FeeRateService(repository);
    for (FeeCode code : FeeCode.values()) {
      FeeRateRequest request = new FeeRateRequest();
      request.setFeeCode(code.name());
      request.setRateVndPerSquareMeter(code == FeeCode.SERVICE_FEE ? 5000L : 7000L);
      request.setEffectiveFrom(FROM);
      UUID id = UUID.randomUUID();
      when(repository.insert(eq(code), any(Long.class), any(), eq(null))).thenReturn(id);
      when(repository.findById(id)).thenReturn(Optional.of(mock(FeeRateResponse.class)));
      assertThat(service.create(request)).isNotNull();
    }
  }

  private OperatingRateInitializer initializer(boolean enabled, long service, long management) {
    return new OperatingRateInitializer(new FeeRateService(repository), repository, enabled, service,
        management, FROM);
  }
}
