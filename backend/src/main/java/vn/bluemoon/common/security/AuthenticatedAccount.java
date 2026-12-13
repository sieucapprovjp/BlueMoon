package vn.bluemoon.common.security;

import java.util.UUID;

/** Principal placed in the security context after a valid access token (A6). */
public record AuthenticatedAccount(UUID accountId, String role, UUID sessionId) {}
