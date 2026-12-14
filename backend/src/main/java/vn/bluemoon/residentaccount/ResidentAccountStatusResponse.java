package vn.bluemoon.residentaccount;

import java.util.UUID;

public record ResidentAccountStatusResponse(UUID householdId, String representativeName, String email,
    String status) {}
