package vn.bluemoon.activation.service;

import java.util.UUID;

public interface PasswordResetEmailAdapter {

  boolean sendPasswordResetEmail(UUID accountId, String email, String resetToken);
}
