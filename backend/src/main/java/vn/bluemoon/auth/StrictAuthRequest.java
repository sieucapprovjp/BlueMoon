package vn.bluemoon.auth;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;

/** Enforce additionalProperties:false for auth requests without changing global JSON settings. */
@JsonAutoDetect(isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public abstract class StrictAuthRequest {
  private boolean knownFieldsOnly = true;

  @JsonAnySetter
  public void rejectUnknownField(String name, Object value) {
    knownFieldsOnly = false;
  }

  @AssertTrue
  @Schema(hidden = true)
  public boolean isKnownFieldsOnly() { return knownFieldsOnly; }
}
