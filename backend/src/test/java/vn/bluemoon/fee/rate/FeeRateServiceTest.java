package vn.bluemoon.fee.rate;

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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.dto.FeeRateCloseRequest;
import vn.bluemoon.fee.rate.dto.FeeRateRequest;
import vn.bluemoon.fee.rate.dto.FeeRateResponse;
import vn.bluemoon.fee.rate.repository.FeeRateRepository;
import vn.bluemoon.fee.rate.service.FeeRateService;

@ExtendWith(MockitoExtension.class)
class FeeRateServiceTest {
  @Mock FeeRateRepository repository;
  @InjectMocks FeeRateService service;

  private FeeRateRequest request(FeeCode code, long rate, LocalDate from, LocalDate to) {
    FeeRateRequest request = new FeeRateRequest();
    request.setFeeCode(code.name());
    request.setRateVndPerSquareMeter(rate);
    request.setEffectiveFrom(from);
    request.setEffectiveTo(to);
    return request;
  }

  private FeeRateResponse response(UUID id, LocalDate to) {
    return new FeeRateResponse(id, FeeCode.SERVICE_FEE, 8500, LocalDate.of(2027, 1, 1), to,
        Instant.EPOCH, Instant.EPOCH);
  }

  @Test
  void rejectsRatesOutsideTheApprovedRange() {
    var serviceLow = request(FeeCode.SERVICE_FEE, 2499, LocalDate.of(2027, 1, 1), null);
    var serviceHigh = request(FeeCode.SERVICE_FEE, 16501, LocalDate.of(2027, 1, 1), null);
    var managementLow = request(FeeCode.MANAGEMENT_FEE, 6999, LocalDate.of(2027, 1, 1), null);

    var low = assertThrows(FeeException.class, () -> service.create(serviceLow));
    assertThat(low.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(low.field()).isEqualTo("rateVndPerSquareMeter");
    assertThrows(FeeException.class, () -> service.create(serviceHigh));
    assertThrows(FeeException.class, () -> service.create(managementLow));
    verify(repository, never()).insert(any(), anyLong(), any(), any());
  }

  @Test
  void rejectsNonMonthBoundariesAndEmptyPeriods() {
    assertThrows(FeeException.class,
        () -> service.create(request(FeeCode.SERVICE_FEE, 8500, LocalDate.of(2027, 1, 2), null)));
    assertThrows(FeeException.class,
        () -> service.create(request(FeeCode.SERVICE_FEE, 8500, LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 2, 2))));
    assertThrows(FeeException.class,
        () -> service.create(request(FeeCode.SERVICE_FEE, 8500, LocalDate.of(2027, 2, 1),
            LocalDate.of(2027, 2, 1))));
  }

  @Test
  void mapsAnExclusionConstraintViolationToOverlap() {
    when(repository.insert(any(), anyLong(), any(), any()))
        .thenThrow(new DataIntegrityViolationException("23P01"));

    var ex = assertThrows(FeeException.class, () -> service.create(
        request(FeeCode.SERVICE_FEE, 8500, LocalDate.of(2027, 1, 1), null)));
    assertThat(ex.status()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(ex.code()).isEqualTo("FEE_RATE_OVERLAP");
  }

  @Test
  void createsAndReturnsTheStoredRate() {
    UUID id = UUID.randomUUID();
    when(repository.insert(eq(FeeCode.SERVICE_FEE), eq(8500L), eq(LocalDate.of(2027, 1, 1)), eq(null)))
        .thenReturn(id);
    when(repository.findById(id)).thenReturn(Optional.of(response(id, null)));

    var created = service.create(request(FeeCode.SERVICE_FEE, 8500, LocalDate.of(2027, 1, 1), null));

    assertThat(created.id()).isEqualTo(id);
  }

  @Test
  void validatesListQueryAndPassesTheDefaultSort() {
    when(repository.count(null, null)).thenReturn(0L);
    when(repository.findAll(eq(null), eq(null), any(), anyInt(), anyLong())).thenReturn(List.of());

    service.list(null, null, PageRequest.of(0, 20));
    ArgumentCaptor<Sort> sort = ArgumentCaptor.forClass(Sort.class);
    verify(repository).findAll(eq(null), eq(null), sort.capture(), anyInt(), anyLong());
    assertThat(sort.getValue().getOrderFor("effectiveFrom")).isNotNull();
    assertThat(sort.getValue().getOrderFor("effectiveFrom").isAscending()).isTrue();

    assertThrows(FeeException.class,
        () -> service.list(null, LocalDate.of(2027, 1, 2), PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service.list(null, null, PageRequest.of(0, 20, Sort.by("collector"))));
    assertThrows(FeeException.class,
        () -> service.list(null, null, PageRequest.of(0, 101)));
    assertThrows(FeeException.class,
        () -> service.list("PARKING_FEE", null, PageRequest.of(0, 20)));
    assertThrows(FeeException.class,
        () -> service.list(null, null, PageRequest.of(0, 20,
            Sort.by(Sort.Order.asc("effectiveFrom"), Sort.Order.asc("feeCode")))));
  }

  @Test
  void closesOnlyAnExistingOpenEndedRate() {
    UUID missing = UUID.randomUUID();
    when(repository.findLockedById(missing)).thenReturn(Optional.empty());
    var notFound = assertThrows(FeeException.class,
        () -> service.close(missing, close(LocalDate.of(2027, 7, 1))));
    assertThat(notFound.status()).isEqualTo(HttpStatus.NOT_FOUND);

    UUID closed = UUID.randomUUID();
    when(repository.findLockedById(closed)).thenReturn(Optional.of(response(closed, LocalDate.of(2027, 7, 1))));
    var conflict = assertThrows(FeeException.class,
        () -> service.close(closed, close(LocalDate.of(2027, 8, 1))));
    assertThat(conflict.code()).isEqualTo("FEE_RATE_ALREADY_CLOSED");

    UUID open = UUID.randomUUID();
    when(repository.findLockedById(open)).thenReturn(Optional.of(response(open, null)));
    assertThrows(FeeException.class,
        () -> service.close(open, close(LocalDate.of(2027, 1, 1))));

    when(repository.findById(open)).thenReturn(Optional.of(response(open, LocalDate.of(2027, 7, 1))));
    var result = service.close(open, close(LocalDate.of(2027, 7, 1)));
    assertThat(result.effectiveTo()).isEqualTo(LocalDate.of(2027, 7, 1));
    verify(repository).close(open, LocalDate.of(2027, 7, 1));
  }

  private FeeRateCloseRequest close(LocalDate to) {
    FeeRateCloseRequest request = new FeeRateCloseRequest();
    request.setEffectiveTo(to);
    return request;
  }
}
