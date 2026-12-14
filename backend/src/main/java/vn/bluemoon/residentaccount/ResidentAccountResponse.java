package vn.bluemoon.residentaccount;

import java.time.Instant;
import java.util.UUID;

public record ResidentAccountResponse(UUID id, String email, String representativeName, String status,
    Instant activatedAt) {}
