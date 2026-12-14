package vn.bluemoon.fee.common;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.bluemoon.common.security.CurrentActor;

/** Paging, sort, enum, month and actor rules shared by the v2.0 parking and utility operations. */
public final class FeeListRules {
  public static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  public static final int MIN_PAGE_SIZE = 1;
  public static final int MAX_PAGE_SIZE = 100;

  private FeeListRules() {}

  /** The signed-in account, required to write audit columns; anonymous writes are rejected. */
  public static UUID requireActor() {
    UUID actor = CurrentActor.accountIdOrNull();
    if (actor == null) throw FeeException.unauthenticated();
    return actor;
  }

  public static LocalDate businessDate(Clock clock) {
    return LocalDate.now(clock.withZone(BUILDING_ZONE));
  }

  public static Sort safeSort(Pageable pageable, Set<String> allowed, Sort defaultSort) {
    int size = pageable.getPageSize();
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw FeeException.validation("size",
          "Page size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE + ".");
    }
    if (pageable.getSort().isUnsorted()) return defaultSort;
    if (pageable.getSort().stream().count() > 1) {
      throw FeeException.validation("sort", "Only one sort field may be supplied.");
    }
    pageable.getSort().forEach(order -> {
      if (!allowed.contains(order.getProperty())) {
        throw FeeException.validation("sort", "Unsupported sort field: " + order.getProperty());
      }
    });
    return pageable.getSort();
  }

  public static int totalPages(long total, int size) {
    return total == 0 ? 0 : (int) ((total + size - 1) / size);
  }

  public static void requireMonth(String field, LocalDate value) {
    if (value == null) throw FeeException.validation(field, "A month boundary is required.");
    if (value.getDayOfMonth() != 1) {
      throw FeeException.validation(field, "The date must be the first day of a month.");
    }
  }

  public static void optionalMonth(String field, LocalDate value) {
    if (value != null) requireMonth(field, value);
  }

  /** Parses an optional filter value; blank means "no filter". */
  public static <E extends Enum<E>> E parseOptional(Class<E> type, String field, String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return Enum.valueOf(type, raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation(field, "Unsupported value: " + raw);
    }
  }

  public static <E extends Enum<E>> E parseRequired(Class<E> type, String field, String raw) {
    E value = parseOptional(type, field, raw);
    if (value == null) throw FeeException.validation(field, "A value is required.");
    return value;
  }

  public static String requiredText(String field, String raw) {
    if (raw == null || raw.isBlank()) throw FeeException.validation(field, "A value is required.");
    return raw.trim();
  }

  public static String optionalText(String field, String raw) {
    if (raw == null) return null;
    if (raw.isBlank()) throw FeeException.validation(field, "The value must not be blank when supplied.");
    return raw.trim();
  }
}
