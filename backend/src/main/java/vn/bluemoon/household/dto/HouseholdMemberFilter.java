package vn.bluemoon.household.dto;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import vn.bluemoon.household.service.HouseholdException;

public record HouseholdMemberFilter(int page, int size, String sort, String status, UUID personId,
    LocalDate dateFrom, LocalDate dateTo) {
  private static final Map<String, String> SORT_COLUMNS = Map.of("startDate", "lower(m.valid_period)",
      "createdAt", "m.created_at");

  public HouseholdMemberFilter {
    if (page < 0) throw HouseholdException.invalid("page", "Page must be nonnegative.");
    if (size < 1 || size > 100) throw HouseholdException.invalid("size", "Size must be from 1 to 100.");
    if (status != null && !Set.of("ACTIVE", "ENDED").contains(status)) {
      throw HouseholdException.invalid("status", "Unsupported membership status.");
    }
    if (dateFrom != null && dateTo != null && !dateFrom.isBefore(dateTo)) {
      throw HouseholdException.invalid("dateTo", "The upper date bound must follow the lower bound.");
    }
    if (sort == null) sort = "startDate,desc";
    String[] parts = sort.split(",", -1);
    if (parts.length != 2 || !SORT_COLUMNS.containsKey(parts[0])
        || !(parts[1].equals("asc") || parts[1].equals("desc"))) {
      throw HouseholdException.invalid("sort", "Unsupported sort field or direction.");
    }
  }

  public String orderBy() {
    String[] parts = sort.split(",");
    return SORT_COLUMNS.get(parts[0]) + " " + parts[1] + ", m.id asc";
  }

  public long offset() { return (long) page * size; }
}
