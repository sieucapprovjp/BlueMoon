package vn.bluemoon.fee.campaign.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class CampaignRequest extends StrictFeeRequest {
  @NotBlank
  private String name;

  private String description;

  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate startDate;

  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate endDate;

  @Positive
  private Long targetAmount;

  @Positive
  private Long suggestedAmount;

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public void setStartDate(LocalDate startDate) {
    this.startDate = startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }

  public void setEndDate(LocalDate endDate) {
    this.endDate = endDate;
  }

  public Long getTargetAmount() {
    return targetAmount;
  }

  public void setTargetAmount(Long targetAmount) {
    this.targetAmount = targetAmount;
  }

  public Long getSuggestedAmount() {
    return suggestedAmount;
  }

  public void setSuggestedAmount(Long suggestedAmount) {
    this.suggestedAmount = suggestedAmount;
  }
}
