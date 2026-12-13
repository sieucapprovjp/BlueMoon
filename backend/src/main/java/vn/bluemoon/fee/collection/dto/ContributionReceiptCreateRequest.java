package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.common.StrictFeeRequest;
import vn.bluemoon.fee.common.StrictInstantDeserializer;
import vn.bluemoon.fee.common.StrictLongDeserializer;

public class ContributionReceiptCreateRequest extends StrictFeeRequest {
  @NotNull
  private UUID campaignId;

  @NotNull
  private UUID householdId;

  @NotNull
  @Min(1)
  @Max(PaymentReceiptCreateRequest.MAX_AMOUNT)
  @JsonDeserialize(using = StrictLongDeserializer.class)
  private Long amount;

  @JsonDeserialize(using = StrictInstantDeserializer.class)
  private Instant paidAt;

  @NotNull
  private PaymentMethod paymentMethod;

  @Size(max = 128)
  private String paymentReference;

  @NotNull
  private String payerName;

  private UUID payerPersonId;

  private String note;

  public UUID getCampaignId() {
    return campaignId;
  }

  public void setCampaignId(UUID campaignId) {
    this.campaignId = campaignId;
  }

  public UUID getHouseholdId() {
    return householdId;
  }

  public void setHouseholdId(UUID householdId) {
    this.householdId = householdId;
  }

  public Long getAmount() {
    return amount;
  }

  public void setAmount(Long amount) {
    this.amount = amount;
  }

  public Instant getPaidAt() {
    return paidAt;
  }

  public void setPaidAt(Instant paidAt) {
    this.paidAt = paidAt;
  }

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public void setPaymentMethod(PaymentMethod paymentMethod) {
    this.paymentMethod = paymentMethod;
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public void setPaymentReference(String paymentReference) {
    this.paymentReference = paymentReference;
  }

  public String getPayerName() {
    return payerName;
  }

  public void setPayerName(String payerName) {
    this.payerName = payerName;
  }

  public UUID getPayerPersonId() {
    return payerPersonId;
  }

  public void setPayerPersonId(UUID payerPersonId) {
    this.payerPersonId = payerPersonId;
  }

  public String getNote() {
    return note;
  }

  public void setNote(String note) {
    this.note = note;
  }
}
