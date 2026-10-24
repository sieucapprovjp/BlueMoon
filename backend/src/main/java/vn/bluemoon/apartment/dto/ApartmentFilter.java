package vn.bluemoon.apartment.dto;

import java.math.BigDecimal;

public record ApartmentFilter(
    String code,
    Short floor,
    String status,
    BigDecimal minArea,
    BigDecimal maxArea
) {}