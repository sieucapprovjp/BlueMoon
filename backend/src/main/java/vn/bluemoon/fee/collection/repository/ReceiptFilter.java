package vn.bluemoon.fee.collection.repository;

import java.time.LocalDate;
import java.util.UUID;
import vn.bluemoon.fee.collection.PaymentMethod;
import vn.bluemoon.fee.collection.ReceiptStatus;

/** Parsed list filters shared by both receipt kinds; the campaign and household apply to contributions only. */
public record ReceiptFilter(
    String receiptNumber,
    PaymentMethod paymentMethod,
    ReceiptStatus status,
    LocalDate paidFrom,
    LocalDate paidTo,
    UUID campaignId,
    UUID householdId) {}
