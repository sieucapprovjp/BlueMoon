package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import vn.bluemoon.fee.common.StrictFeeRequest;
import vn.bluemoon.fee.common.StrictLongDeserializer;

public class PaymentAllocationRequest extends StrictFeeRequest {
  @NotNull
  private UUID mandatoryChargeId;

  @NotNull
  @Min(1)
  @Max(PaymentReceiptCreateRequest.MAX_AMOUNT)
  @JsonDeserialize(using = StrictLongDeserializer.class)
  private Long amount;

  public UUID getMandatoryChargeId() {
    return mandatoryChargeId;
  }

  public void setMandatoryChargeId(UUID mandatoryChargeId) {
    this.mandatoryChargeId = mandatoryChargeId;
  }

  public Long getAmount() {
    return amount;
  }

  public void setAmount(Long amount) {
    this.amount = amount;
  }
}
