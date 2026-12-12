package vn.bluemoon.fee.rate.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class FeeRateCloseRequest extends StrictFeeRequest {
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
