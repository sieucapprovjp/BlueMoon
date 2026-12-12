package vn.bluemoon.fee.campaign.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.fee.campaign.CampaignStatus;
import vn.bluemoon.fee.campaign.dto.CampaignListResponse;
import vn.bluemoon.fee.campaign.dto.CampaignRequest;
import vn.bluemoon.fee.campaign.dto.CampaignResponse;
import vn.bluemoon.fee.campaign.repository.CampaignRepository;
import vn.bluemoon.fee.common.FeeException;

@Service
public class CampaignService {
  static final int MIN_PAGE_SIZE = 1;
  static final int MAX_PAGE_SIZE = 100;
  private static final Set<String> SORT_FIELDS = Set.of(
      "name", "startDate", "endDate", "status", "createdAt");

  private final CampaignRepository repository;

  public CampaignService(CampaignRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public CampaignListResponse list(String q, String status, LocalDate dateFrom, LocalDate dateTo,
      Pageable pageable) {
    CampaignStatus parsedStatus = parseStatus(status);
    if (dateFrom != null && dateTo != null && !dateFrom.isBefore(dateTo)) {
      throw FeeException.validation("dateTo", "dateTo must be after dateFrom.");
    }
    Sort sort = safeSort(pageable);
    long total = repository.count(q, parsedStatus, dateFrom, dateTo);
    List<CampaignResponse> items = repository.findAll(
        q, parsedStatus, dateFrom, dateTo, sort, pageable.getPageSize(), pageable.getOffset());
    int totalPages = total == 0 ? 0 : (int) ((total + pageable.getPageSize() - 1) / pageable.getPageSize());
    return new CampaignListResponse(
        items, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
  }

  @Transactional(readOnly = true)
  public CampaignResponse get(UUID id) {
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No contribution campaign exists for this id."));
  }

  @Transactional
  public CampaignResponse create(CampaignRequest request) {
    validateRequest(request);
    UUID id = repository.insert(request.getName().trim(), trimToNull(request.getDescription()),
        request.getStartDate(), request.getEndDate(), request.getTargetAmount(),
        request.getSuggestedAmount());
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No contribution campaign exists for this id."));
  }

  @Transactional
  public CampaignResponse update(UUID id, CampaignRequest request) {
    CampaignStatus status = lockStatus(id);
    if (status != CampaignStatus.DRAFT) {
      throw FeeException.conflict("CAMPAIGN_STATE_CONFLICT",
          "Only a DRAFT campaign can be replaced.");
    }
    validateRequest(request);
    repository.update(id, request.getName().trim(), trimToNull(request.getDescription()),
        request.getStartDate(), request.getEndDate(), request.getTargetAmount(),
        request.getSuggestedAmount());
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No contribution campaign exists for this id."));
  }

  @Transactional
  public CampaignResponse activate(UUID id) {
    if (lockStatus(id) != CampaignStatus.DRAFT) {
      throw FeeException.conflict("CAMPAIGN_STATE_CONFLICT", "Only a DRAFT campaign can be activated.");
    }
    repository.updateStatus(id, CampaignStatus.ACTIVE);
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No contribution campaign exists for this id."));
  }

  @Transactional
  public CampaignResponse close(UUID id) {
    if (lockStatus(id) != CampaignStatus.ACTIVE) {
      throw FeeException.conflict("CAMPAIGN_STATE_CONFLICT", "Only an ACTIVE campaign can be closed.");
    }
    repository.updateStatus(id, CampaignStatus.CLOSED);
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No contribution campaign exists for this id."));
  }

  @Transactional
  public CampaignResponse cancel(UUID id) {
    CampaignStatus status = lockStatus(id);
    if (status == CampaignStatus.CLOSED || status == CampaignStatus.CANCELLED) {
      throw FeeException.conflict("CAMPAIGN_STATE_CONFLICT",
          "A CLOSED or CANCELLED campaign cannot be cancelled.");
    }
    if (repository.hasNonReversedReceipt(id)) {
      throw FeeException.conflict("CAMPAIGN_HAS_CONTRIBUTIONS",
          "A campaign with a non-reversed contribution receipt cannot be cancelled.");
    }
    repository.updateStatus(id, CampaignStatus.CANCELLED);
    return repository.findById(id)
        .orElseThrow(() -> FeeException.notFound("No contribution campaign exists for this id."));
  }

  private CampaignStatus lockStatus(UUID id) {
    return repository.lockStatus(id)
        .orElseThrow(() -> FeeException.notFound("No contribution campaign exists for this id."));
  }

  private void validateRequest(CampaignRequest request) {
    if (request.getName() == null || request.getName().isBlank()) {
      throw FeeException.validation("name", "A campaign name is required.");
    }
    if (request.getStartDate() == null || request.getEndDate() == null) {
      throw FeeException.validation("startDate", "Campaign start and end dates are required.");
    }
    if (request.getEndDate().isBefore(request.getStartDate())) {
      throw FeeException.validation("endDate", "endDate must be on or after startDate.");
    }
    if (request.getTargetAmount() != null && request.getTargetAmount() <= 0) {
      throw FeeException.validation("targetAmount", "targetAmount must be positive.");
    }
    if (request.getSuggestedAmount() != null && request.getSuggestedAmount() <= 0) {
      throw FeeException.validation("suggestedAmount", "suggestedAmount must be positive.");
    }
  }

  private CampaignStatus parseStatus(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return CampaignStatus.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("status", "Unsupported campaign status: " + raw);
    }
  }

  private String trimToNull(String value) {
    if (value == null) return null;
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private Sort safeSort(Pageable pageable) {
    int size = pageable.getPageSize();
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw FeeException.validation("size",
          "Page size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE + ".");
    }
    if (pageable.getSort().isUnsorted()) {
      return Sort.by(Sort.Order.desc("startDate"));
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
