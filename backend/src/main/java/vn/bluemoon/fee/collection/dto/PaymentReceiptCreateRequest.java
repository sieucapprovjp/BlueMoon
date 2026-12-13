package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.common.StrictFeeRequest;
import vn.bluemoon.fee.common.StrictInstantDeserializer;
import vn.bluemoon.fee.common.StrictLongDeserializer;

public class PaymentReceiptCreateRequest extends StrictFeeRequest {
  public static final long MAX_AMOUNT = 1_000_000_000_000L;

  @NotNull
  @Min(1)
  @Max(MAX_AMOUNT)
  @JsonDeserialize(using = StrictLongDeserializer.class)
  private Long totalAmount;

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

  @NotEmpty
  @Size(max = 100)
  @Valid
  private List<@NotNull PaymentAllocationRequest> allocations;

  public Long getTotalAmount() {
    return totalAmount;
  }

  public void setTotalAmount(Long totalAmount) {
    this.totalAmount = totalAmount;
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

  public List<PaymentAllocationRequest> getAllocations() {
    return allocations;
  }

  public void setAllocations(List<PaymentAllocationRequest> allocations) {
    this.allocations = allocations;
  }
}
