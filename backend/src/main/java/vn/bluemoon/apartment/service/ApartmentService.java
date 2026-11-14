package vn.bluemoon.apartment.service;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.apartment.dto.ApartmentFilter;
import vn.bluemoon.apartment.dto.ApartmentListResponse;
import vn.bluemoon.apartment.dto.ApartmentRequest;
import vn.bluemoon.apartment.dto.ApartmentResponse;
import vn.bluemoon.apartment.entity.Apartment;
import vn.bluemoon.apartment.repository.ApartmentRepository;

@Service
public class ApartmentService {

  private final ApartmentRepository repository;

  public ApartmentService(ApartmentRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true)
  public ApartmentListResponse list(ApartmentFilter filter, Pageable pageable) {
    Specification<Apartment> spec = buildSpecification(filter);
    Page<ApartmentResponse> page = repository.findAll(spec, pageable).map(ApartmentResponse::from);
    return ApartmentListResponse.from(page);
  }

  private static Specification<Apartment> buildSpecification(ApartmentFilter filter) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (filter.code() != null && !filter.code().isBlank()) {
        predicates.add(cb.like(cb.lower(root.get("code")), "%" + filter.code().toLowerCase() + "%"));
      }
      if (filter.floor() != null) {
        predicates.add(cb.equal(root.get("floor"), filter.floor()));
      }
      if ("ACTIVE".equalsIgnoreCase(filter.status())) {
        predicates.add(cb.isNull(root.get("retiredAt")));
      } else if ("RETIRED".equalsIgnoreCase(filter.status())) {
        predicates.add(cb.isNotNull(root.get("retiredAt")));
      }
      if (filter.minArea() != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("areaSquareMeters"), filter.minArea()));
      }
      if (filter.maxArea() != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("areaSquareMeters"), filter.maxArea()));
      }
      return cb.and(predicates.toArray(new Predicate[0]));
    };
  }

  @Transactional(readOnly = true)
  public ApartmentResponse getById(UUID id) {
    return ApartmentResponse.from(findOrThrow(id));
  }

  @Transactional
  public ApartmentResponse create(ApartmentRequest request) {
    String code = Apartment.normalizeCode(request.code());
    if (repository.existsByCode(code)) {
      throw new ApartmentConflictException("An apartment with code '" + code + "' already exists.");
    }
    Apartment apartment = new Apartment(code, request.floor(), request.areaSquareMeters());
    return ApartmentResponse.from(repository.save(apartment));
  }

  @Transactional
  public ApartmentResponse update(UUID id, ApartmentRequest request) {
    Apartment apartment = findOrThrow(id);
    String code = Apartment.normalizeCode(request.code());
    if (!code.equals(apartment.getCode()) && repository.existsByCode(code)) {
      throw new ApartmentConflictException("An apartment with code '" + code + "' already exists.");
    }
    apartment.updateDetails(code, request.floor(), request.areaSquareMeters());
    return ApartmentResponse.from(apartment);
  }

  @Transactional
  public ApartmentResponse retire(UUID id) {
    Apartment apartment = findOrThrow(id);
    if (apartment.isRetired()) {
      throw new ApartmentConflictException("Apartment is already retired.");
    }
    apartment.retire();
    return ApartmentResponse.from(apartment);
  }

  @Transactional
  public ApartmentResponse restore(UUID id) {
    Apartment apartment = findOrThrow(id);
    if (!apartment.isRetired()) {
      throw new ApartmentConflictException("Apartment is already active.");
    }
    apartment.restore();
    return ApartmentResponse.from(apartment);
  }

  private Apartment findOrThrow(UUID id) {
    return repository.findById(id)
        .orElseThrow(() -> new ApartmentNotFoundException("Apartment not found: " + id));
  }
}