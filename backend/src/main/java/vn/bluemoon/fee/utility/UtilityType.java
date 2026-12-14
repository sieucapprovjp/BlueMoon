package vn.bluemoon.fee.utility;

public enum UtilityType {
  ELECTRICITY(true),
  WATER(true),
  INTERNET(false);

  private final boolean metered;

  UtilityType(boolean metered) {
    this.metered = metered;
  }

  /** Whether meter readings may be recorded for this utility. */
  public boolean metered() {
    return metered;
  }
}
