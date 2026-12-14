package vn.bluemoon.residentaccount;

import java.util.UUID;

public record ResidentAccountInvitationResponse(UUID householdId, String email, String status,
    boolean activationEmailSent) {}
