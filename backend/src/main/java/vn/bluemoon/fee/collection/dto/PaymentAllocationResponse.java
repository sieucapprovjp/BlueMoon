package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.collection.ChargeFamily;
import vn.bluemoon.fee.rate.FeeCode;

/**
 * One allocation line. Exactly one charge id is present, matching {@code chargeFamily}.
 * {@code feeCode} is present only for MANDATORY lines so v1.0 clients keep working.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentAllocationResponse(
    UUID id,
    ChargeFamily chargeFamily,
    String chargeCode,
    UUID mandatoryChargeId,
    UUID parkingChargeId,
    UUID utilityChargeId,
    UUID apartmentId,
    String apartmentCode,
    LocalDate billingMonth,
    FeeCode feeCode,
    long amount) {}
