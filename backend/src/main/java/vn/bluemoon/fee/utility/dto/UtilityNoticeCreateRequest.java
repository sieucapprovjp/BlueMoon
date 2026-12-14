package vn.bluemoon.fee.utility.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.common.StrictDateDeserializer;
import vn.bluemoon.fee.common.StrictFeeRequest;
import vn.bluemoon.fee.common.StrictLongDeserializer;

/** A provider notice; also the payload part of a replacement. Readings are whole meter units. */
public class UtilityNoticeCreateRequest extends StrictFeeRequest {
  @NotNull
  private UUID apartmentId;

  @NotBlank
  private String utilityType;

  @NotNull
  @JsonDeserialize(using = StrictDateDeserializer.class)
  private LocalDate serviceMonth;

  @NotBlank
  @Size(max = 120)
  private String provider;

  @Size(max = 128)
  private String providerReference;

  @NotNull
  @Positive
  @Max(1_000_000_000_000L)
  @JsonDeserialize(using = StrictLongDeserializer.class)
  private Long amount;

  @PositiveOrZero
  @JsonDeserialize(using = StrictLongDeserializer.class)
  private Long readingFrom;

  @PositiveOrZero
  @JsonDeserialize(using = StrictLongDeserializer.class)
  private Long readingTo;

  public UUID getApartmentId() {
    return apartmentId;
  }

  public void setApartmentId(UUID apartmentId) {
    this.apartmentId = apartmentId;
  }

  public String getUtilityType() {
    return utilityType;
  }

  public void setUtilityType(String utilityType) {
    this.utilityType = utilityType;
  }

  public LocalDate getServiceMonth() {
    return serviceMonth;
  }

  public void setServiceMonth(LocalDate serviceMonth) {
    this.serviceMonth = serviceMonth;
  }

  public String getProvider() {
    return provider;
  }

  public void setProvider(String provider) {
    this.provider = provider;
  }

  public String getProviderReference() {
    return providerReference;
  }

  public void setProviderReference(String providerReference) {
    this.providerReference = providerReference;
  }

  public Long getAmount() {
    return amount;
  }

  public void setAmount(Long amount) {
    this.amount = amount;
  }

  public Long getReadingFrom() {
    return readingFrom;
  }

  public void setReadingFrom(Long readingFrom) {
    this.readingFrom = readingFrom;
  }

  public Long getReadingTo() {
    return readingTo;
  }

  public void setReadingTo(Long readingTo) {
    this.readingTo = readingTo;
  }
}
