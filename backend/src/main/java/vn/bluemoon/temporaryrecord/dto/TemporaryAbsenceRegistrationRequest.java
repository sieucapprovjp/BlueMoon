package vn.bluemoon.temporaryrecord.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public class TemporaryAbsenceRegistrationRequest extends StrictTemporaryRecordRequest {
  @NotNull public UUID personId;
  @NotNull public UUID householdId;
  @JsonDeserialize(using = TemporaryRecordDateDeserializer.class)
  @NotNull public LocalDate startDate;
  @JsonDeserialize(using = TemporaryRecordDateDeserializer.class)
  @NotNull public LocalDate expectedEndDate;
  @JsonDeserialize(using = TemporaryRecordTextDeserializer.class)
  @NotBlank public String destination;
  @JsonDeserialize(using = TemporaryRecordTextDeserializer.class)
  @NotBlank public String reason;
}
