package vn.bluemoon.fee.parking;

import java.util.Locale;
import java.util.regex.Pattern;
import vn.bluemoon.fee.common.FeeException;

/** Plate normalization of ADR-020: trimmed, uppercase, without whitespace, hyphens or dots. */
public final class PlateNumbers {
  private static final Pattern SEPARATORS = Pattern.compile("[\\p{Z}\\s.\\-]");
  private static final Pattern VALID = Pattern.compile("[0-9A-Z]{4,12}");

  private PlateNumbers() {}

  public static String normalize(String raw) {
    return raw == null ? "" : SEPARATORS.matcher(raw.trim().toUpperCase(Locale.ROOT)).replaceAll("");
  }

  /** Normalizes and validates a plate; a plate that does not fit {@code [0-9A-Z]{4,12}} is a 422. */
  public static String require(String field, String raw) {
    String plate = normalize(raw);
    if (!VALID.matcher(plate).matches()) {
      throw FeeException.validation(field,
          "A plate must contain 4 to 12 letters or digits after removing spaces, hyphens and dots.");
    }
    return plate;
  }

  public static boolean isValid(String normalized) {
    return VALID.matcher(normalized).matches();
  }
}
