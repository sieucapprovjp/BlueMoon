package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;

/** Body of the parking preview and confirm operations. */
public class ParkingChargeMonthRequest extends StrictFeeRequest {
  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate billingMonth;

  public LocalDate getBillingMonth() {
    return billingMonth;
  }

  public void setBillingMonth(LocalDate billingMonth) {
    this.billingMonth = billingMonth;
  }
}
