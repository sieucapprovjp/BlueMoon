package vn.bluemoon.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.bluemoon.common.security.AuthenticatedResident;
import vn.bluemoon.residentaccount.ResidentAccountChecker;

/**
 * Authenticates Bearer access tokens; invalid or absent tokens, and tokens of accounts that are no longer
 * {@code ACTIVE}, leave the request anonymous.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {
  private static final String BEARER = "Bearer ";
  private final JwtService jwtService;
  private final ActiveAccountChecker activeAccounts;
  private final ResidentAccountChecker activeResidents;

  /** {@code activeAccounts} may be null only in slice tests that have no database. */
  public JwtAuthenticationFilter(JwtService jwtService, ActiveAccountChecker activeAccounts) {
    this(jwtService, activeAccounts, null);
  }

  public JwtAuthenticationFilter(JwtService jwtService, ActiveAccountChecker activeAccounts,
      ResidentAccountChecker activeResidents) {
    this.jwtService = jwtService;
    this.activeAccounts = activeAccounts;
    this.activeResidents = activeResidents;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith(BEARER)) {
      String token = header.substring(BEARER.length()).trim();
      jwtService.verifyResident(token)
          .filter(resident -> activeResidents == null
              || activeResidents.isActive(resident.residentAccountId(), resident.sessionId()))
          .ifPresent(resident -> SecurityContextHolder.getContext().setAuthentication(
              new UsernamePasswordAuthenticationToken(resident, null,
                  List.of(new SimpleGrantedAuthority("ROLE_RESIDENT")))));
      if (SecurityContextHolder.getContext().getAuthentication() == null) {
        jwtService.verify(token)
            .filter(account -> activeAccounts == null || activeAccounts.isActive(account.accountId()))
            .ifPresent(account -> SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(account, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + account.role())))));
      }
    }
    chain.doFilter(request, response);
  }
}
