package vn.bluemoon.residentaccount;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ResidentPortalResponse(UUID householdId, String representativeName, String apartmentCode,
    String occupancyType, List<Member> members, List<MandatoryFee> mandatoryFees, List<ParkingCharge> parkingCharges,
    List<UtilityCharge> utilityCharges, List<Contribution> contributions) {
  public record Member(UUID id, String fullName, boolean currentHead) {}
  public record MandatoryFee(String billingMonth, LocalDate dueDate, String feeCode, long amountDue,
      long amountCollected, long outstanding, String settlementStatus) {}
  public record ParkingCharge(String billingMonth, LocalDate dueDate, String plateNumber, String feeCode,
      long amountDue, long amountCollected, long outstanding, String settlementStatus) {}
  public record UtilityCharge(String serviceMonth, LocalDate dueDate, String utilityType, String provider,
      long amountDue, long amountCollected, long outstanding, String settlementStatus) {}
  public record Contribution(String receiptNumber, String campaignName, long amount, Instant paidAt) {}
}
