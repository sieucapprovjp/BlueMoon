package vn.bluemoon.config;

import java.util.List;
import java.util.UUID;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import vn.bluemoon.common.security.AuthenticatedAccount;

public final class JwtAuthenticationToken extends AbstractAuthenticationToken {
  private final UUID accountId;
  private final UUID sessionId;
  private final String role;

  public JwtAuthenticationToken(UUID accountId, UUID sessionId, String role) {
    super(List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    this.accountId = accountId;
    this.sessionId = sessionId;
    this.role = role;
    setAuthenticated(true);
  }

  public UUID accountId() { return accountId; }
  public UUID sessionId() { return sessionId; }
  @Override public Object getCredentials() { return null; }
  @Override public Object getPrincipal() { return new AuthenticatedAccount(accountId, role, sessionId); }
}
