package vn.bluemoon.fee.collection.dto;

import jakarta.validation.constraints.NotBlank;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class ReceiptReverseRequest extends StrictFeeRequest {
  @NotBlank
  private String reason;

  public String getReason() {
    return reason;
  }

  public void setReason(String reason) {
    this.reason = reason;
  }
}
