package vn.bluemoon.fee.parking.service;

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
import vn.bluemoon.fee.common.FeeListRules;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.parking.dto.VehicleFeeRateListResponse;
import vn.bluemoon.fee.parking.dto.VehicleFeeRateRequest;
import vn.bluemoon.fee.parking.dto.VehicleFeeRateResponse;
import vn.bluemoon.fee.parking.repository.VehicleFeeRateRepository;
import vn.bluemoon.fee.rate.dto.FeeRateCloseRequest;

/** FR-V2-002/003/006: effective-dated per-vehicle parking rates; amounts are configured data, never defaults. */
@Service
public class VehicleFeeRateService {
  private static final Set<String> SORT_FIELDS = Set.of(
      "feeCode", "effectiveFrom", "rateVndPerVehicle", "createdAt");

  private final VehicleFeeRateRepository repository;

  public VehicleFeeRateService(VehicleFeeRateRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public VehicleFeeRateListResponse list(String feeCode, LocalDate effectiveMonth, Pageable pageable) {
    ParkingFeeCode code = FeeListRules.parseOptional(ParkingFeeCode.class, "feeCode", feeCode);
    FeeListRules.optionalMonth("effectiveMonth", effectiveMonth);
    Sort sort = FeeListRules.safeSort(pageable, SORT_FIELDS, Sort.by(Sort.Order.asc("effectiveFrom")));
    long total = repository.count(code, effectiveMonth);
    List<VehicleFeeRateResponse> items = repository.findAll(code, effectiveMonth, sort,
        pageable.getPageSize(), pageable.getOffset());
    return new VehicleFeeRateListResponse(items, pageable.getPageNumber(), pageable.getPageSize(),
        total, FeeListRules.totalPages(total, pageable.getPageSize()));
  }

  @Transactional
  public VehicleFeeRateResponse create(VehicleFeeRateRequest request) {
    UUID actor = FeeListRules.requireActor();
    ParkingFeeCode code = FeeListRules.parseRequired(ParkingFeeCode.class, "feeCode", request.getFeeCode());
    if (request.getRateVndPerVehicle() == null || request.getRateVndPerVehicle() <= 0) {
      throw FeeException.validation("rateVndPerVehicle", "A positive whole-VND rate is required.");
    }
    FeeListRules.requireMonth("effectiveFrom", request.getEffectiveFrom());
    if (request.getEffectiveTo() != null) {
      FeeListRules.requireMonth("effectiveTo", request.getEffectiveTo());
      if (!request.getEffectiveTo().isAfter(request.getEffectiveFrom())) {
        throw FeeException.validation("effectiveTo", "effectiveTo must be after effectiveFrom.");
      }
    }
    UUID id;
    try {
      id = repository.insert(code, request.getRateVndPerVehicle(), request.getEffectiveFrom(),
          request.getEffectiveTo(), actor);
    } catch (DataIntegrityViolationException ex) {
      throw FeeException.conflict("VEHICLE_FEE_RATE_OVERLAP",
          "The period overlaps an existing period of the same fee code.");
    }
    return repository.findById(id).orElseThrow(this::notFound);
  }

  @Transactional
  public VehicleFeeRateResponse close(UUID id, FeeRateCloseRequest request) {
    UUID actor = FeeListRules.requireActor();
    LocalDate effectiveTo = request.getEffectiveTo();
    FeeListRules.requireMonth("effectiveTo", effectiveTo);
    VehicleFeeRateResponse current = repository.findLockedById(id).orElseThrow(this::notFound);
    if (current.effectiveTo() != null) {
      throw FeeException.conflict("VEHICLE_FEE_RATE_ALREADY_CLOSED", "The rate already has an effectiveTo.");
    }
    if (!effectiveTo.isAfter(current.effectiveFrom())) {
      throw FeeException.validation("effectiveTo",
          "The close month must be after the first effective month of the rate.");
    }
    repository.close(id, effectiveTo, actor);
    return repository.findById(id).orElseThrow(this::notFound);
  }

  private FeeException notFound() {
    return FeeException.notFound("No parking rate exists for this id.");
  }
}
