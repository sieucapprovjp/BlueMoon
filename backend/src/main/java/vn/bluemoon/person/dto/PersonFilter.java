package vn.bluemoon.person.dto;

public record PersonFilter(
        String q,
        String nationalId,
        String email,
        String phone,
        String status
) {}