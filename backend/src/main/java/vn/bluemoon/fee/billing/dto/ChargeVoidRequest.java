package vn.bluemoon.fee.billing.dto;

import jakarta.validation.constraints.NotBlank;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class ChargeVoidRequest extends StrictFeeRequest {
  @NotBlank
  private String reason;

  public String getReason() {
    return reason;
  }

  public void setReason(String reason) {
    this.reason = reason;
  }
}
