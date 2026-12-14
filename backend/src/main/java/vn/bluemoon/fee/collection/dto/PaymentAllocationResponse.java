package vn.bluemoon.fee.collection.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.collection.ChargeFamily;
import vn.bluemoon.fee.parking.ParkingFeeCode;
import vn.bluemoon.fee.utility.UtilityType;

/**
 * One allocation line. Exactly one charge id is present, matching {@code chargeFamily}.
 * {@code serviceMonth} is the billing month of a mandatory or parking charge and the service month
 * of a utility charge; the remaining context fields are family specific.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentAllocationResponse(
    UUID id,
    ChargeFamily chargeFamily,
    LocalDate serviceMonth,
    UUID mandatoryChargeId,
    UUID parkingChargeId,
    UUID utilityChargeId,
    UUID apartmentId,
    String apartmentCode,
    LocalDate billingMonth,
    FeeCode feeCode,
    ParkingFeeCode vehicleFeeCode,
    UUID vehicleRegistrationId,
    UtilityType utilityType,
    String provider,
    long amount) {}
