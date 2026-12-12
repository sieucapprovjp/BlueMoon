package vn.bluemoon.fee.billing.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BillingPreviewApartment(
    UUID apartmentId,
    String apartmentCode,
    UUID ownerPersonId,
    BigDecimal areaSquareMeters,
    List<BillingPreviewChargeLine> charges,
    long totalAmountDue) {}
