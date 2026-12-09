package vn.bluemoon.temporaryrecord.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;

/** Enforce additionalProperties:false locally without changing other features' JSON settings. */
@JsonAutoDetect(isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public abstract class StrictTemporaryRecordRequest {
  private boolean knownFieldsOnly = true;

  @JsonAnySetter
  public void rejectUnknownField(String name, Object value) {
    knownFieldsOnly = false;
  }

  @AssertTrue
  @Schema(hidden = true)
  public boolean isKnownFieldsOnly() { return knownFieldsOnly; }
}
