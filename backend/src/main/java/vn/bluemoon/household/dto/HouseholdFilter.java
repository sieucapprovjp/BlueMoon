package vn.bluemoon.household.dto;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import vn.bluemoon.household.service.HouseholdException;

public record HouseholdFilter(int page, int size, String sort, String q, String status, UUID apartmentId,
    UUID headPersonId, UUID memberPersonId) {
  private static final Map<String, String> SORT_COLUMNS = Map.of("createdAt", "h.created_at",
      "updatedAt", "h.updated_at");

  public HouseholdFilter {
    if (page < 0) throw HouseholdException.invalid("page", "Page must be nonnegative.");
    if (size < 1 || size > 100) throw HouseholdException.invalid("size", "Size must be from 1 to 100.");
    if (status != null && !Set.of("ACTIVE", "CLOSED").contains(status)) {
      throw HouseholdException.invalid("status", "Unsupported lifecycle status.");
    }
    if (sort == null) sort = "createdAt,desc";
    String[] parts = sort.split(",", -1);
    if (parts.length != 2 || !SORT_COLUMNS.containsKey(parts[0])
        || !(parts[1].equals("asc") || parts[1].equals("desc"))) {
      throw HouseholdException.invalid("sort", "Unsupported sort field or direction.");
    }
  }

  public String orderBy() {
    String[] parts = sort.split(",");
    return SORT_COLUMNS.get(parts[0]) + " " + parts[1] + ", h.id asc";
  }

  public long offset() { return (long) page * size; }
}
