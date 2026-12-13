package vn.bluemoon.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.RequestIdFilter;
import vn.bluemoon.config.SecurityConfig;
import vn.bluemoon.person.controller.PersonController;
import vn.bluemoon.person.service.PersonService;

/** A6: real SecurityConfig and JwtService; feature routes are guarded by role, auth routes by their own rules. */
@WebMvcTest(controllers = {AuthController.class, AccountActivationController.class, PersonController.class},
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = {"FRONTEND_ORIGIN=http://localhost:5173",
        "app.auth.jwt-secret=0123456789abcdef0123456789abcdef"})
@Import({SecurityConfig.class, JwtService.class, RequestIdFilter.class, ApiExceptionHandler.class,
    AuthExceptionHandler.class})
class AuthGuardWebTest {
  @Autowired MockMvc mvc;
  @Autowired JwtService jwt;
  @MockitoBean AuthService authService;
  @MockitoBean AccessTokenSessionVerifier accessTokenSessions;
  @MockitoBean AccountActivationService activation;
  @MockitoBean AccountRepository accounts;
  @MockitoBean AccountSelfService self;
  @MockitoBean PersonService people;

  @BeforeEach
  void allowTokensWithActiveSessions() {
    when(accessTokenSessions.isActive(any())).thenReturn(true);
  }

  private String bearer(String role) {
    return "Bearer " + jwt.issueAccessToken(UUID.randomUUID(), role, UUID.randomUUID(), Instant.now());
  }

  @Test
  void featureRoutesRequireAToken() throws Exception {
    mvc.perform(get("/api/v1/people")).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    mvc.perform(get("/api/v1/people").header("Authorization", "Bearer garbage")).andExpect(status().isUnauthorized());
  }

  @Test
  void adminAndStaffMayUseFeatureRoutes() throws Exception {
    for (String role : new String[] {Account.ROLE_ADMIN, Account.ROLE_STAFF}) {
      int code = mvc.perform(get("/api/v1/people").header("Authorization", bearer(role))).andReturn()
          .getResponse().getStatus();
      assertThat(code).isNotIn(401, 403);
    }
  }

  @Test
  void unknownRolesAreForbidden() throws Exception {
    mvc.perform(get("/api/v1/people").header("Authorization", bearer("GUEST"))).andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"));
  }

  @Test
  void revokedOrDisabledSessionsCannotUseAnOtherwiseValidAccessToken() throws Exception {
    when(accessTokenSessions.isActive(any())).thenReturn(false);
    mvc.perform(get("/api/v1/people").header("Authorization", bearer(Account.ROLE_STAFF)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
  }

  @Test
  void loginAndActivationArePublicButValidateInput() throws Exception {
    mvc.perform(post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"\",\"password\":\"\"}"))
        .andExpect(status().isUnprocessableEntity());
    mvc.perform(post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON)
        .content("{\"email\":\"a@b.co\",\"password\":\"x\",\"extra\":1}")).andExpect(status().isUnprocessableEntity());
    mvc.perform(post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON).content("{bad"))
        .andExpect(status().isBadRequest());
    mvc.perform(post("/api/v1/accounts/" + UUID.randomUUID() + "/activate").contentType(MediaType.APPLICATION_JSON)
        .content("{\"token\":\"\",\"newPassword\":\"\"}")).andExpect(status().isUnprocessableEntity());
  }

  @Test
  void invalidRefreshTokenReturns401() throws Exception {
    when(authService.refresh(any())).thenReturn(Optional.empty());
    mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
        .content("{\"refreshToken\":\"nope\"}")).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
  }

  @Test
  void logoutAndMeNeedAnAccessToken() throws Exception {
    mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/v1/auth/logout").header("Authorization", bearer(Account.ROLE_STAFF)))
        .andExpect(status().isNoContent());
  }
}
