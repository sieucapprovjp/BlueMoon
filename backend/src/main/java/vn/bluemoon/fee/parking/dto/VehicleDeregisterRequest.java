package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class VehicleDeregisterRequest extends StrictFeeRequest {
  /** First day the vehicle is no longer registered (exclusive end of the registration). */
  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate effectiveTo;

  public LocalDate getEffectiveTo() {
    return effectiveTo;
  }

  public void setEffectiveTo(LocalDate effectiveTo) {
    this.effectiveTo = effectiveTo;
  }
}
