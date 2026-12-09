package vn.bluemoon.temporaryrecord.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class TemporaryRecordEndRequest extends StrictTemporaryRecordRequest {
  @JsonDeserialize(using = TemporaryRecordDateDeserializer.class)
  @NotNull public LocalDate actualEndDate;
}
