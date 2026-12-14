package vn.bluemoon.activation.service;

import java.util.UUID;

public interface ActivationEmailAdapter {

  boolean sendActivationEmail(UUID accountId, String email, String activationToken);

  boolean sendResidentActivationEmail(UUID accountId, String email, String activationToken);
}
