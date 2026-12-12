package vn.bluemoon.event;

import java.util.UUID;

public record AccountCreatedEvent(UUID accountId, String email, String activationToken) {
}
