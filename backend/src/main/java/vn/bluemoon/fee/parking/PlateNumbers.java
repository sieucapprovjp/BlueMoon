package vn.bluemoon.fee.parking;

import java.util.Locale;
import java.util.regex.Pattern;
import vn.bluemoon.fee.common.FeeException;

/** Plate normalization of the database schema: trimmed, uppercase, without whitespace, nonblank. */
public final class PlateNumbers {
  public static final int MAX_LENGTH = 32;
  private static final Pattern WHITESPACE = Pattern.compile("[\\p{Z}\\s]");

  private PlateNumbers() {}

  public static String normalize(String raw) {
    return raw == null ? "" : WHITESPACE.matcher(raw.toUpperCase(Locale.ROOT)).replaceAll("");
  }

  /** Normalizes and validates a plate; a blank or over-long plate is a 422. */
  public static String require(String field, String raw) {
    String plate = normalize(raw);
    if (plate.isEmpty()) {
      throw FeeException.validation(field, "A plate number is required.");
    }
    if (plate.length() > MAX_LENGTH) {
      throw FeeException.validation(field, "A plate number may have at most " + MAX_LENGTH + " characters.");
    }
    return plate;
  }
}
