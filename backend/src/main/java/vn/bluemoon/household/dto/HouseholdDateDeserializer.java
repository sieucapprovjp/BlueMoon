package vn.bluemoon.household.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** The contract requires an ISO calendar date string, not the array or timestamp forms Jackson also accepts. */
public class HouseholdDateDeserializer extends JsonDeserializer<LocalDate> {
  @Override
  public LocalDate deserialize(JsonParser parser, DeserializationContext context) throws IOException {
    if (!parser.hasToken(JsonToken.VALUE_STRING)) {
      return (LocalDate) context.handleUnexpectedToken(LocalDate.class, parser);
    }
    String value = parser.getText();
    if (value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
      try {
        LocalDate date = LocalDate.parse(value);
        if (date.getYear() > 0) return date;
      } catch (DateTimeParseException ignored) {
        // Fall through to the uniform parse failure below.
      }
    }
    throw context.weirdStringException(value, LocalDate.class, "Expected an ISO calendar date.");
  }
}
