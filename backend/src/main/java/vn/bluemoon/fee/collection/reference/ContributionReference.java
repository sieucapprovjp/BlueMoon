package vn.bluemoon.fee.collection.reference;

import java.time.LocalDate;
import java.util.UUID;

/** Read-only facts the contribution service needs from the campaign, household, and apartment tables. */
public final class ContributionReference {
  private ContributionReference() {}

  public record Campaign(UUID id, String name, String status, LocalDate startDate, LocalDate endDate) {}

  public record Occupancy(UUID id, UUID apartmentId, String apartmentCode) {}
}
