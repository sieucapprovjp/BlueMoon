package vn.bluemoon.fee.collection.repository;

import java.util.UUID;

/** A charge row locked for the duration of a receipt transaction. */
public record LockedPaymentCharge(UUID id, boolean active, long amountDue) {}
