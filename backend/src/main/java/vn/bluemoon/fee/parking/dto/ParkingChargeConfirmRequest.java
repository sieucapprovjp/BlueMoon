package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class ParkingChargeConfirmRequest extends StrictFeeRequest {
  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate month;

  public LocalDate getMonth() {
    return month;
  }

  public void setMonth(LocalDate month) {
    this.month = month;
  }
}
