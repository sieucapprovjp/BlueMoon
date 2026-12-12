package vn.bluemoon.fee.rate.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.rate.dto.FeeRateCloseRequest;
import vn.bluemoon.fee.rate.dto.FeeRateListResponse;
import vn.bluemoon.fee.rate.dto.FeeRateRequest;
import vn.bluemoon.fee.rate.dto.FeeRateResponse;
import vn.bluemoon.fee.rate.repository.FeeRateRepository;

@Service
public class FeeRateService {
  static final long MIN_SERVICE_RATE = 2_500;
  static final long MAX_SERVICE_RATE = 16_500;
  static final long MIN_MANAGEMENT_RATE = 7_000;
  static final int MIN_PAGE_SIZE = 1;
  static final int MAX_PAGE_SIZE = 100;
  private static final Set<String> SORT_FIELDS = Set.of(
      "feeCode", "effectiveFrom", "rateVndPerSquareMeter", "createdAt");

  private final FeeRateRepository repository;

  public FeeRateService(FeeRateRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public FeeRateListResponse list(String feeCode, LocalDate effectiveMonth, Pageable pageable) {
    FeeCode code = parseFeeCode(feeCode);
    if (effectiveMonth != null) requireMonth("effectiveMonth", effectiveMonth);
    Sort sort = safeSort(pageable);
    long total = repository.count(code, effectiveMonth);
    List<FeeRateResponse> items = repository.findAll(
        code, effectiveMonth, sort, pageable.getPageSize(), pageable.getOffset());
    int totalPages = total == 0 ? 0 : (int) ((total + pageable.getPageSize() - 1) / pageable.getPageSize());
    return new FeeRateListResponse(items, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
  }

  @Transactional(readOnly = true)
  public FeeRateResponse get(UUID id) {
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No fee rate exists for this id."));
  }

  @Transactional
  public FeeRateResponse create(FeeRateRequest request) {
    FeeCode code = validateRequest(request);
    UUID id;
    try {
      id = repository.insert(code, request.getRateVndPerSquareMeter(),
          request.getEffectiveFrom(), request.getEffectiveTo());
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict("FEE_RATE_OVERLAP",
          "The period overlaps an existing period of the same fee code.");
    }
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No fee rate exists for this id."));
  }

  @Transactional
  public FeeRateResponse close(UUID id, FeeRateCloseRequest request) {
    LocalDate effectiveTo = request.getEffectiveTo();
    requireMonth("effectiveTo", effectiveTo);
    FeeRateResponse current = repository.findLockedById(id)
        .orElseThrow(() -> FeeException.notFound("No fee rate exists for this id."));
    if (current.effectiveTo() != null) {
      throw FeeException.conflict("FEE_RATE_ALREADY_CLOSED",
          "The rate already has an effectiveTo.");
    }
    if (!effectiveTo.isAfter(current.effectiveFrom())) {
      throw FeeException.validation("effectiveTo",
          "The close month must be after the rate's first effective month.");
    }
    repository.close(id, effectiveTo);
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No fee rate exists for this id."));
  }

  private FeeCode validateRequest(FeeRateRequest request) {
    FeeCode code = parseFeeCode(request.getFeeCode());
    if (code == null) {
      throw FeeException.validation("feeCode", "A fixed mandatory fee type is required.");
    }
    Long rate = request.getRateVndPerSquareMeter();
    if (rate == null) {
      throw FeeException.validation("rateVndPerSquareMeter", "A rate is required.");
    }
    switch (code) {
      case SERVICE_FEE -> {
        if (rate < MIN_SERVICE_RATE || rate > MAX_SERVICE_RATE) {
          throw FeeException.validation("rateVndPerSquareMeter",
              "A service rate must be between 2,500 and 16,500 VND per square metre per month.");
        }
      }
      case MANAGEMENT_FEE -> {
        if (rate < MIN_MANAGEMENT_RATE) {
          throw FeeException.validation("rateVndPerSquareMeter",
              "A management rate must be at least 7,000 VND per square metre per month.");
        }
      }
    }
    requireMonth("effectiveFrom", request.getEffectiveFrom());
    if (request.getEffectiveTo() != null) {
      requireMonth("effectiveTo", request.getEffectiveTo());
      if (!request.getEffectiveTo().isAfter(request.getEffectiveFrom())) {
        throw FeeException.validation("effectiveTo",
            "effectiveTo must be after effectiveFrom.");
      }
    }
    return code;
  }

  private FeeCode parseFeeCode(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return FeeCode.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("feeCode", "Unsupported fee code: " + raw);
    }
  }

  private void requireMonth(String field, LocalDate value) {
    if (value == null) {
      throw FeeException.validation(field, "A month boundary is required.");
    }
    if (value.getDayOfMonth() != 1) {
      throw FeeException.validation(field, "The date must be the first day of a month.");
    }
  }

  private Sort safeSort(Pageable pageable) {
    int size = pageable.getPageSize();
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw FeeException.validation("size",
          "Page size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE + ".");
    }
    if (pageable.getSort().isUnsorted()) {
      return Sort.by(Sort.Order.asc("effectiveFrom"));
    }
    if (pageable.getSort().stream().count() > 1) {
      throw FeeException.validation("sort", "Only one sort field may be supplied.");
    }
    pageable.getSort().forEach(order -> {
      if (!SORT_FIELDS.contains(order.getProperty())) {
        throw FeeException.validation("sort", "Unsupported sort field: " + order.getProperty());
      }
    });
    return pageable.getSort();
  }
}
