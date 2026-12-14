package vn.bluemoon.residentaccount;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Read-only parking and utility charges of the resident's current household. Amounts are
 * informational: the apartment owner stays liable for them.
 */
public record ResidentChargesResponse(UUID householdId, List<Item> parkingCharges, List<Item> utilityCharges) {
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Item(String chargeFamily, LocalDate serviceMonth, UUID apartmentId, String apartmentCode,
      String vehicleType, String plateNumber, String utilityType, String provider, long amountDue,
      long amountCollected, long outstanding, String paymentStatus, boolean informational) {}
}
