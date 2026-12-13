package vn.bluemoon.fee.common;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import java.io.IOException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

/** Timestamps are ISO-8601 strings with an explicit offset; reject numbers, bare dates, and arrays. */
public class StrictInstantDeserializer extends JsonDeserializer<Instant> {
  @Override
  public Instant deserialize(JsonParser parser, DeserializationContext context) throws IOException {
    if (!parser.hasToken(JsonToken.VALUE_STRING)) {
      return (Instant) context.handleUnexpectedToken(Instant.class, parser);
    }
    String value = parser.getText();
    try {
      return OffsetDateTime.parse(value).toInstant();
    } catch (DateTimeParseException ex) {
      throw context.weirdStringException(value, Instant.class,
          "Expected an ISO-8601 timestamp with an offset.");
    }
  }
}
