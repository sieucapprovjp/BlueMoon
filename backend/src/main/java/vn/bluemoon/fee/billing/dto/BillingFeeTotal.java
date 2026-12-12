package vn.bluemoon.fee.billing.dto;

import vn.bluemoon.fee.rate.FeeCode;

public record BillingFeeTotal(
    FeeCode feeCode,
    long chargeCount,
    long totalAmountDue) {}
