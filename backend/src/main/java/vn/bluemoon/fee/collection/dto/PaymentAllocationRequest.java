package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import vn.bluemoon.fee.common.StrictFeeRequest;
import vn.bluemoon.fee.common.StrictLongDeserializer;

/**
 * One positive amount applied to one charge. Exactly one of the three charge ids identifies it
 * (ADR-018, ADR-020); the service rejects zero or several with a 422.
 */
public class PaymentAllocationRequest extends StrictFeeRequest {
  private UUID mandatoryChargeId;

  private UUID parkingChargeId;

  private UUID utilityChargeId;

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

  public UUID getParkingChargeId() {
    return parkingChargeId;
  }

  public void setParkingChargeId(UUID parkingChargeId) {
    this.parkingChargeId = parkingChargeId;
  }

  public UUID getUtilityChargeId() {
    return utilityChargeId;
  }

  public void setUtilityChargeId(UUID utilityChargeId) {
    this.utilityChargeId = utilityChargeId;
  }

  public Long getAmount() {
    return amount;
  }

  public void setAmount(Long amount) {
    this.amount = amount;
  }
}
