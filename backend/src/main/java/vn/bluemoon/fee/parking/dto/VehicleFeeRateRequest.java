package vn.bluemoon.fee.parking.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;
import vn.bluemoon.fee.common.StrictLongDeserializer;

public class VehicleFeeRateRequest extends StrictFeeRequest {
  @NotBlank
  private String feeCode;

  @NotNull
  @Positive
  @Max(1_000_000_000_000L)
  @JsonDeserialize(using = StrictLongDeserializer.class)
  private Long rateVndPerVehicle;

  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate effectiveFrom;

  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate effectiveTo;

  public String getFeeCode() {
    return feeCode;
  }

  public void setFeeCode(String feeCode) {
    this.feeCode = feeCode;
  }

  public Long getRateVndPerVehicle() {
    return rateVndPerVehicle;
  }

  public void setRateVndPerVehicle(Long rateVndPerVehicle) {
    this.rateVndPerVehicle = rateVndPerVehicle;
  }

  public LocalDate getEffectiveFrom() {
    return effectiveFrom;
  }

  public void setEffectiveFrom(LocalDate effectiveFrom) {
    this.effectiveFrom = effectiveFrom;
  }

  public LocalDate getEffectiveTo() {
    return effectiveTo;
  }

  public void setEffectiveTo(LocalDate effectiveTo) {
    this.effectiveTo = effectiveTo;
  }
}
