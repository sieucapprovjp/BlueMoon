package vn.bluemoon.config;

import io.jsonwebtoken.*;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.bluemoon.auth.exception.*;
import vn.bluemoon.auth.service.JwtService;
import vn.bluemoon.auth.service.RefreshSessionService;

@Component
@ConditionalOnBean(JwtService.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private final JwtService jwtService;
  private final RefreshSessionService refreshSessionService;

  public JwtAuthenticationFilter(JwtService jwtService, RefreshSessionService refreshSessionService) {
    this.jwtService = jwtService;
    this.refreshSessionService = refreshSessionService;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain chain) throws ServletException, IOException {

    // Skip auth endpoints entirely - they are permitAll
    String path = request.getRequestURI();
    if (path.equals("/api/v1/auth") || path.equals("/api/v1/auth/refresh")
        || path.equals("/api/v1/auth/request-reset") || path.equals("/api/v1/auth/reset")
        || (path.matches("/api/v1/accounts/[^/]+/activate"))) {
      chain.doFilter(request, response);
      return;
    }

    String authHeader = request.getHeader("Authorization");
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      chain.doFilter(request, response);
      return;
    }

    String token = authHeader.substring(7);
    if (token.isBlank()) {
      chain.doFilter(request, response);
      return;
    }

    try {
      Claims claims = jwtService.parseAndValidate(token);
      UUID accountId = jwtService.subjectAccountId(claims);
      UUID sessionId = jwtService.sessionId(claims);
      if (!refreshSessionService.isSessionActive(sessionId)) {
        chain.doFilter(request, response);
        return;
      }

      SecurityContext ctx = SecurityContextHolder.createEmptyContext();
      ctx.setAuthentication(new JwtAuthenticationToken(accountId, sessionId, jwtService.role(claims)));
      SecurityContextHolder.setContext(ctx);

      MDC.put("accountId", accountId.toString());
    } catch (InvalidTokenException e) {
      // Invalid token - do not set authentication, let downstream handle 401
      // Clear any stale MDC
      MDC.remove("accountId");
    } catch (Exception e) {
      // Unexpected error - clear MDC and continue without auth
      MDC.remove("accountId");
    }

    chain.doFilter(request, response);
  }
}
