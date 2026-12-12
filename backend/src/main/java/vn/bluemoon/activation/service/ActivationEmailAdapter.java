package vn.bluemoon.activation.service;

import java.util.UUID;

public interface ActivationEmailAdapter {

  void sendActivationEmail(UUID accountId, String email, String activationToken);
}
