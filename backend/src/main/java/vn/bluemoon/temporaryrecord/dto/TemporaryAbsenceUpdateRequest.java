package vn.bluemoon.temporaryrecord.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Pattern;

public class TemporaryAbsenceUpdateRequest extends TemporaryRecordUpdateRequest {
  @JsonSetter(nulls = Nulls.FAIL)
  @JsonDeserialize(using = TemporaryRecordTextDeserializer.class)
  @Pattern(regexp = "(?s).*\\S.*")
  public String destination;

  @Override
  public String location() { return destination; }
}
