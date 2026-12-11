package vn.bluemoon.apartment.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ApartmentFilter(
    String code,
    Short floor,
    String status,
    BigDecimal minArea,
    BigDecimal maxArea,
    UUID ownerId,
    UUID householdId
) {
  public ApartmentFilter(String code, Short floor, String status, BigDecimal minArea, BigDecimal maxArea) {
    this(code, floor, status, minArea, maxArea, null, null);
  }
}