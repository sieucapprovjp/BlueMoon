package vn.bluemoon.fee.billing.dto;

import java.util.UUID;
import vn.bluemoon.fee.rate.FeeCode;

public record BillingPreviewChargeLine(
    FeeCode feeCode,
    UUID feeRateId,
    long rateVndPerSquareMeter,
    long amountDue) {}
