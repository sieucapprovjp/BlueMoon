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

/** Authenticates Bearer tokens only while their account and refresh-session family remain active. */
public class JwtAuthenticationFilter extends OncePerRequestFilter {
  private static final String BEARER = "Bearer ";
  private final JwtService jwtService;
  private final AccessTokenSessionVerifier sessions;

  public JwtAuthenticationFilter(JwtService jwtService, AccessTokenSessionVerifier sessions) {
    this.jwtService = jwtService;
    this.sessions = sessions;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith(BEARER)) {
      jwtService.verify(header.substring(BEARER.length()).trim()).filter(sessions::isActive).ifPresent(account -> {
        var authentication = new UsernamePasswordAuthenticationToken(account, null,
            List.of(new SimpleGrantedAuthority("ROLE_" + account.role())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
      });
    }
    chain.doFilter(request, response);
  }
}
