package vn.bluemoon.fee.collection.dto;

import java.util.List;

public record PaymentReceiptListResponse(
    List<PaymentReceiptResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
