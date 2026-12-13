package vn.bluemoon.household.service;

import java.util.UUID;

public class HouseholdNotFoundException extends RuntimeException {
  public HouseholdNotFoundException(UUID id) {
    super("Household not found with id: " + id);
  }
  public HouseholdNotFoundException(String message) { super(message); }
}