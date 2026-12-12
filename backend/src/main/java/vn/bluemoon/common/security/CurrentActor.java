package vn.bluemoon.common.security;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Resolves the authenticated account id for audit columns; null when no JWT principal exists. */
public final class CurrentActor {
  private CurrentActor() {}

  public static UUID accountIdOrNull() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedAccount account) {
      return account.accountId();
    }
    return null;
  }
}
