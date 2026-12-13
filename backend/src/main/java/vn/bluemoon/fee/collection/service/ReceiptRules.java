package vn.bluemoon.fee.collection.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;
import vn.bluemoon.fee.common.FeeException;

/** Validation shared by the mandatory-fee and contribution receipt services. */
final class ReceiptRules {
  static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  static final int MIN_PAGE_SIZE = 1;
  static final int MAX_PAGE_SIZE = 100;
  /** Browsers and servers rarely agree to the second; a receipt may be stamped slightly ahead. */
  static final Duration CLOCK_SKEW = Duration.ofMinutes(5);

  private ReceiptRules() {}

  static String requiredText(String field, String value, String label) {
    if (value == null || value.isBlank()) {
      throw FeeException.validation(field, label + " is required.");
    }
    return value.trim();
  }

  /** Optional text may be omitted, but a supplied value must not be blank. */
  static String optionalText(String field, String value) {
    if (value == null) return null;
    if (value.isBlank()) {
      throw FeeException.validation(field, "The value must not be blank when it is supplied.");
    }
    return value.trim();
  }

  static Instant resolvePaidAt(Instant requested, Clock clock) {
    Instant now = clock.instant();
    if (requested == null) return now;
    if (requested.isAfter(now.plus(CLOCK_SKEW))) {
      throw FeeException.validation("paidAt", "paidAt must not be in the future.");
    }
    return requested;
  }

  static LocalDate businessDate(Instant instant) {
    return instant.atZone(BUILDING_ZONE).toLocalDate();
  }

  static PaymentMethod parseMethod(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return PaymentMethod.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("paymentMethod", "Unsupported payment method: " + raw);
    }
  }

  static ReceiptStatus parseStatus(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return ReceiptStatus.valueOf(raw);
    } catch (IllegalArgumentException ex) {
      throw FeeException.validation("status", "Unsupported receipt status: " + raw);
    }
  }

  static String parseNumber(String raw) {
    if (raw == null || raw.isBlank()) return null;
    return raw.trim();
  }

  static void checkRange(LocalDate from, LocalDate to) {
    if (from != null && to != null && from.isAfter(to)) {
      throw FeeException.validation("paidFrom", "paidFrom must be on or before paidTo.");
    }
  }

  static Sort safeSort(Pageable pageable, Set<String> allowed) {
    int size = pageable.getPageSize();
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw FeeException.validation("size",
          "Page size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE + ".");
    }
    if (pageable.getSort().isUnsorted()) return Sort.unsorted();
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

  static int totalPages(long total, int size) {
    return total == 0 ? 0 : (int) ((total + size - 1) / size);
  }
}
