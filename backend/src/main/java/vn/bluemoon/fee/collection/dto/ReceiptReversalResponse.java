package vn.bluemoon.fee.collection.dto;

import java.time.Instant;
import java.util.UUID;

public record ReceiptReversalResponse(String reason, Instant reversedAt, UUID reversedBy) {}
