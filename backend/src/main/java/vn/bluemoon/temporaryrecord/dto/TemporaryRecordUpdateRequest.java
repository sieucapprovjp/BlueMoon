package vn.bluemoon.temporaryrecord.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;

/** Partial update of a registered record; an omitted field keeps its stored value, an explicit null is malformed. */
public abstract class TemporaryRecordUpdateRequest extends StrictTemporaryRecordRequest {
  @JsonSetter(nulls = Nulls.FAIL)
  @JsonDeserialize(using = TemporaryRecordDateDeserializer.class)
  public LocalDate startDate;
  @JsonSetter(nulls = Nulls.FAIL)
  @JsonDeserialize(using = TemporaryRecordDateDeserializer.class)
  public LocalDate expectedEndDate;
  @JsonSetter(nulls = Nulls.FAIL)
  @JsonDeserialize(using = TemporaryRecordTextDeserializer.class)
  @Pattern(regexp = "(?s).*\\S.*")
  public String reason;

  /** The destination or previous location, depending on the record type. */
  public abstract String location();
}
