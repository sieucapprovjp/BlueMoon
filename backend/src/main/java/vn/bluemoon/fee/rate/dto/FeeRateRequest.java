package vn.bluemoon.fee.rate.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class FeeRateRequest extends StrictFeeRequest {
  @NotBlank
  private String feeCode;

  @NotNull
  @Positive
  private Long rateVndPerSquareMeter;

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

  public Long getRateVndPerSquareMeter() {
    return rateVndPerSquareMeter;
  }

  public void setRateVndPerSquareMeter(Long rateVndPerSquareMeter) {
    this.rateVndPerSquareMeter = rateVndPerSquareMeter;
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
