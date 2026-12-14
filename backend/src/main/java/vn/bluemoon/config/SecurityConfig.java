package vn.bluemoon.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.auth.ActiveAccountChecker;
import vn.bluemoon.auth.JwtAuthenticationFilter;
import vn.bluemoon.auth.JwtService;
import vn.bluemoon.residentaccount.ResidentAccountChecker;
import vn.bluemoon.common.exception.ApiError;

@Configuration
public class SecurityConfig {
  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper,
      CorsConfigurationSource corsConfigurationSource, ObjectProvider<JwtService> jwtService,
      ObjectProvider<ActiveAccountChecker> activeAccounts,
      ObjectProvider<ResidentAccountChecker> activeResidents,
      @Value("${springdoc.api-docs.enabled:false}") boolean docsEnabled) throws Exception {
    // Slice tests without the auth beans install no JWT filter and rely on mock users; requests stay denied.
    jwtService.ifAvailable(jwt -> http.addFilterBefore(new JwtAuthenticationFilter(jwt,
        activeAccounts.getIfAvailable(), activeResidents.getIfAvailable()), UsernamePasswordAuthenticationFilter.class));
    http.cors(cors -> cors.configurationSource(corsConfigurationSource))
        .csrf(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> {
          auth.requestMatchers(HttpMethod.GET, "/health").permitAll();
          if (docsEnabled) {
            auth.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**",
                "/v3/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**").permitAll();
          }
          // A4/A6: public authentication entry points (credentials or single-use tokens are the proof).
          auth.requestMatchers(HttpMethod.POST, "/api/v1/auth", "/api/v1/auth/refresh",
              "/api/v1/auth/request-reset", "/api/v1/auth/reset", "/api/v1/accounts/*/activate",
              "/api/v1/resident/auth", "/api/v1/resident/auth/refresh",
              "/api/v1/resident/accounts/*/activate").permitAll();
          auth.requestMatchers("/api/v1/auth/logout", "/api/v1/auth/change-password", "/api/v1/me")
              .hasAnyRole(Account.ROLE_ADMIN, Account.ROLE_STAFF);
          auth.requestMatchers("/api/v1/resident/auth/logout", "/api/v1/resident/portal")
              .hasRole("RESIDENT");
          // FR-AUTH-014: only the account administrator issues, disables or restores staff accounts.
          auth.requestMatchers("/api/v1/accounts", "/api/v1/accounts/*/send-replacement-activation-link",
              "/api/v1/accounts/*/disable", "/api/v1/accounts/*/restore").hasRole(Account.ROLE_ADMIN);
          // A6 (FR-AUTH-014): ACCOUNT_ADMIN and STAFF may use every v1.0 feature lane.
          auth.requestMatchers("/api/v1/apartments/**", "/api/v1/people/**", "/api/v1/households/**",
              "/api/v1/temporary-absences/**", "/api/v1/temporary-residences/**",
              "/api/v1/fee-rates/**", "/api/v1/contribution-campaigns/**",
              "/api/v1/billing-cycles/**", "/api/v1/mandatory-charges/**",
              "/api/v1/payment-receipts/**", "/api/v1/contribution-receipts/**",
              "/api/v1/vehicles/**", "/api/v1/vehicle-fee-rates/**", "/api/v1/parking-charges/**",
              "/api/v1/utility-notices/**", "/api/v1/utility-charges/**",
              "/api/v1/statistics/**")
              .hasAnyRole(Account.ROLE_ADMIN, Account.ROLE_STAFF);
          auth.requestMatchers("/api/v1/resident/**").hasRole("RESIDENT");
          auth.anyRequest().denyAll();
        })
        .exceptionHandling(errors -> errors
            .authenticationEntryPoint((request, response, exception) ->
                writeError(mapper, response, 401, "UNAUTHENTICATED", "Authentication is required."))
            .accessDeniedHandler((request, response, exception) ->
                writeError(mapper, response, 403, "ACCESS_DENIED", "Access is denied.")));
    return http.build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource(@Value("${FRONTEND_ORIGIN}") String origin) {
    URI uri = URI.create(origin);
    if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
        || uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
        || uri.getFragment() != null || (uri.getPath() != null && !uri.getPath().isEmpty())) {
      throw new IllegalArgumentException("FRONTEND_ORIGIN must be an exact HTTP(S) origin without a trailing slash.");
    }
    CorsConfiguration cors = new CorsConfiguration();
    cors.setAllowedOrigins(List.of(origin));
    cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    cors.setExposedHeaders(List.of("X-Request-Id"));
    cors.setAllowCredentials(false);
    cors.setMaxAge(3600L);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", cors);
    return source;
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  private static void writeError(ObjectMapper mapper, HttpServletResponse response, int status,
      String code, String message) throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    mapper.writeValue(response.getOutputStream(), ApiError.of(code, message));
  }
}
