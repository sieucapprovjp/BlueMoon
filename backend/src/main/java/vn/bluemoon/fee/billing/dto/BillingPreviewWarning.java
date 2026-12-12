package vn.bluemoon.fee.billing.dto;

import java.util.UUID;
import vn.bluemoon.fee.billing.BillingPreviewWarningCode;

public record BillingPreviewWarning(
    BillingPreviewWarningCode code,
    UUID apartmentId,
    String apartmentCode) {}
