package vn.bluemoon.fee.billing.dto;

import java.time.LocalDate;
import java.util.List;

public record BillingCyclePreviewResponse(
    LocalDate month,
    List<BillingRateSnapshot> rates,
    List<BillingFeeTotal> totals,
    List<BillingPreviewApartment> apartments,
    List<BillingPreviewWarning> warnings) {}
