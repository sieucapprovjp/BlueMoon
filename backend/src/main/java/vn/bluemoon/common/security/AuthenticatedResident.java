package vn.bluemoon.common.security;

import java.util.UUID;

/** Principal for the separate household-representative identity domain. */
public record AuthenticatedResident(UUID residentAccountId, UUID sessionId) {}
