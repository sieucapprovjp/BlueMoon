package vn.bluemoon.household.service;

public class HouseholdConflictException extends RuntimeException {
  private final String code;
  public HouseholdConflictException(String code, String message) {
    super(message);
    this.code = code;
  }
  public String getCode() { return code; }
}