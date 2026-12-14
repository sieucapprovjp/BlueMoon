package vn.bluemoon.fee.utility.dto;

import jakarta.validation.constraints.NotBlank;

/** The full corrected payload plus the reason retained on the voided predecessor. */
public class UtilityNoticeReplaceRequest extends UtilityNoticeCreateRequest {
  @NotBlank
  private String reason;

  public String getReason() {
    return reason;
  }

  public void setReason(String reason) {
    this.reason = reason;
  }
}
