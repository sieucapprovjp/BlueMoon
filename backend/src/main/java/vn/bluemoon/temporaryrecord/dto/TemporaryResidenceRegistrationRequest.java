package vn.bluemoon.temporaryrecord.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public class TemporaryResidenceRegistrationRequest extends StrictTemporaryRecordRequest {
  @NotNull public UUID personId;
  @NotNull public UUID householdId;
  @NotNull public UUID apartmentId;
  @JsonDeserialize(using = TemporaryRecordDateDeserializer.class)
  @NotNull public LocalDate startDate;
  @JsonDeserialize(using = TemporaryRecordDateDeserializer.class)
  @NotNull public LocalDate expectedEndDate;
  @JsonDeserialize(using = TemporaryRecordTextDeserializer.class)
  @NotBlank public String previousLocation;
  @JsonDeserialize(using = TemporaryRecordTextDeserializer.class)
  @NotBlank public String reason;
}
