package vn.bluemoon.fee.billing.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;

public class BillingCycleConfirmRequest extends StrictFeeRequest {
  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate month;

  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate dueDate;

  public LocalDate getMonth() {
    return month;
  }

  public void setMonth(LocalDate month) {
    this.month = month;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public void setDueDate(LocalDate dueDate) {
    this.dueDate = dueDate;
  }
}
