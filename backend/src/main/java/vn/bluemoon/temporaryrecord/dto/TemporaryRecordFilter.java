package vn.bluemoon.temporaryrecord.dto;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import vn.bluemoon.temporaryrecord.service.TemporaryRecordException;

public record TemporaryRecordFilter(int page, int size, String sort, UUID personId,
    UUID householdId, String status, LocalDate dateFrom, LocalDate dateTo) {
  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "startDate", "start_date", "expectedEndDate", "expected_end_date", "createdAt", "created_at");

  public TemporaryRecordFilter {
    if (page < 0) throw TemporaryRecordException.invalid("page", "Page must be nonnegative.");
    if (size < 1 || size > 100) throw TemporaryRecordException.invalid("size", "Size must be from 1 to 100.");
    if (status != null && !Set.of("REGISTERED", "ENDED", "CANCELLED").contains(status)) {
      throw TemporaryRecordException.invalid("status", "Unsupported lifecycle status.");
    }
    if (dateFrom != null && dateTo != null && !dateFrom.isBefore(dateTo)) {
      throw TemporaryRecordException.invalid("dateTo", "The upper date bound must follow the lower bound.");
    }
    if (sort == null) sort = "startDate,desc";
    String[] parts = sort.split(",", -1);
    if (parts.length != 2 || !SORT_COLUMNS.containsKey(parts[0])
        || !(parts[1].equals("asc") || parts[1].equals("desc"))) {
      throw TemporaryRecordException.invalid("sort", "Unsupported sort field or direction.");
    }
  }

  public String orderBy() {
    String[] parts = sort.split(",");
    return SORT_COLUMNS.get(parts[0]) + " " + parts[1] + ", id asc";
  }

  public long offset() { return (long) page * size; }
}
