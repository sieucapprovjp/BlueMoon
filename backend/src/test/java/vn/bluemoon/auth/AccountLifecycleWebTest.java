package vn.bluemoon.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.account.repository.AccountRepository;
import vn.bluemoon.activation.service.ActivationEmailAdapter;
import vn.bluemoon.auth.admin.AccountAdminController;
import vn.bluemoon.auth.admin.AccountAdminService;
import vn.bluemoon.auth.reset.PasswordResetController;
import vn.bluemoon.auth.reset.PasswordResetMailer;
import vn.bluemoon.auth.reset.PasswordResetService;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.RequestIdFilter;
import vn.bluemoon.config.SecurityConfig;

/** Role rules and request/response shapes of the lane A account operations. */
@WebMvcTest(controllers = {AccountAdminController.class, PasswordResetController.class, AuthController.class},
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = {"FRONTEND_ORIGIN=http://localhost:5173",
        "app.auth.jwt-secret=0123456789abcdef0123456789abcdef"})
@Import({SecurityConfig.class, JwtService.class, RequestIdFilter.class, ApiExceptionHandler.class,
    AuthExceptionHandler.class})
class AccountLifecycleWebTest {
  private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

  @Autowired MockMvc mvc;
  @Autowired JwtService jwt;
  @MockitoBean AccountAdminService admin;
  @MockitoBean ActivationEmailAdapter email;
  @MockitoBean PasswordResetService resets;
  @MockitoBean PasswordResetMailer mailer;
  @MockitoBean AuthService authService;
  @MockitoBean AccessTokenSessionVerifier accessTokenSessions;
  @MockitoBean AccountSelfService self;
  @MockitoBean AccountRepository accounts;

  @BeforeEach
  void allowTokensWithActiveSessions() {
    when(accessTokenSessions.isActive(any())).thenReturn(true);
  }

  private String bearer(String role) {
    return "Bearer " + jwt.issueAccessToken(UUID.randomUUID(), role, UUID.randomUUID(), Instant.now());
  }

  private Account account(String status) {
    Account a = new Account();
    a.setId(UUID.randomUUID());
    a.setEmail("staff@example.com");
    a.setFullName("Staff One");
    a.setRole(Account.ROLE_STAFF);
    a.setStatus(status);
    a.setCreatedAt(Instant.parse("2026-12-13T00:00:00Z"));
    a.setUpdatedAt(Instant.parse("2026-12-13T00:00:00Z"));
    return a;
  }

  @Test
  void onlyTheAdministratorMayManageAccounts() throws Exception {
    String id = UUID.randomUUID().toString();
    String[][] operations = {
        {"GET", "/api/v1/accounts"},
        {"POST", "/api/v1/accounts"},
        {"POST", "/api/v1/accounts/" + id + "/send-replacement-activation-link"},
        {"POST", "/api/v1/accounts/" + id + "/disable"},
        {"POST", "/api/v1/accounts/" + id + "/restore"},
    };
    for (String[] op : operations) {
      var anonymous = "GET".equals(op[0]) ? get(op[1]) : post(op[1]).contentType(JSON).content("{}");
      mvc.perform(anonymous).andExpect(status().isUnauthorized());
      var staff = ("GET".equals(op[0]) ? get(op[1]) : post(op[1]).contentType(JSON).content("{}"))
          .header("Authorization", bearer(Account.ROLE_STAFF));
      mvc.perform(staff).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"));
    }
  }

  @Test
  void issuingReturns201WithTheSendOutcome() throws Exception {
    Account created = account(Account.STATUS_PENDING_ACTIVATION);
    when(admin.issueStaff(anyString(), anyString(), any(), any()))
        .thenReturn(new AccountAdminService.Issued(created, "raw"));
    when(email.sendActivationEmail(any(), anyString(), anyString())).thenReturn(false);

    mvc.perform(post("/api/v1/accounts").header("Authorization", bearer(Account.ROLE_ADMIN)).contentType(JSON)
        .content("{\"email\":\"staff@example.com\",\"fullName\":\"Staff One\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("PENDING_ACTIVATION"))
        .andExpect(jsonPath("$.activationEmailSent").value(false))
        .andExpect(jsonPath("$.activationToken").doesNotExist());
  }

  @Test
  void aFailingEmailAdapterNeverFailsTheIssue() throws Exception {
    when(admin.issueStaff(anyString(), anyString(), any(), any()))
        .thenReturn(new AccountAdminService.Issued(account(Account.STATUS_PENDING_ACTIVATION), "raw"));
    when(email.sendActivationEmail(any(), anyString(), anyString())).thenThrow(new IllegalStateException("boom"));

    mvc.perform(post("/api/v1/accounts").header("Authorization", bearer(Account.ROLE_ADMIN)).contentType(JSON)
        .content("{\"email\":\"staff@example.com\",\"fullName\":\"Staff One\"}"))
        .andExpect(status().isCreated()).andExpect(jsonPath("$.activationEmailSent").value(false));
  }

  @Test
  void issuingValidatesTheBody() throws Exception {
    String admin = bearer(Account.ROLE_ADMIN);
    for (String body : new String[] {"{}", "{\"email\":\"not-an-email\",\"fullName\":\"A\"}",
        "{\"email\":\"a@b.co\",\"fullName\":\"A\",\"role\":\"ACCOUNT_ADMIN\"}"}) {
      mvc.perform(post("/api/v1/accounts").header("Authorization", admin).contentType(JSON).content(body))
          .andExpect(status().isUnprocessableEntity());
    }
  }

  @Test
  void disableNeedsANonBlankReason() throws Exception {
    mvc.perform(post("/api/v1/accounts/" + UUID.randomUUID() + "/disable")
        .header("Authorization", bearer(Account.ROLE_ADMIN)).contentType(JSON).content("{\"reason\":\"  \"}"))
        .andExpect(status().isUnprocessableEntity());
  }

  @Test
  void listingIsFlat() throws Exception {
    when(admin.list(anyInt(), anyInt())).thenReturn(new PageImpl<>(List.of(account(Account.STATUS_ACTIVE))));

    mvc.perform(get("/api/v1/accounts").header("Authorization", bearer(Account.ROLE_ADMIN)))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].email").value("staff@example.com"))
        .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.page").value(0));
  }

  @Test
  void resetRequestsAreAnonymousAndAlwaysNeutral() throws Exception {
    when(resets.request(anyString())).thenReturn(Optional.empty());

    mvc.perform(post("/api/v1/auth/request-reset").contentType(JSON).content("{\"email\":\"who@example.com\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.message").isNotEmpty());
    when(resets.request(anyString()))
        .thenReturn(Optional.of(new PasswordResetService.ResetLink("who@example.com", "tok")));
    mvc.perform(post("/api/v1/auth/request-reset").contentType(JSON).content("{\"email\":\"who@example.com\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.message").isNotEmpty());
    mvc.perform(post("/api/v1/auth/request-reset").contentType(JSON).content("{\"email\":\"nope\"}"))
        .andExpect(status().isUnprocessableEntity());
    mvc.perform(post("/api/v1/auth/request-reset").contentType(JSON).content("{bad"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void resetPasswordIsAnonymousAndValidatesTheBody() throws Exception {
    mvc.perform(post("/api/v1/auth/reset").contentType(JSON).content("{\"token\":\"\",\"newPassword\":\"\"}"))
        .andExpect(status().isUnprocessableEntity());
    when(resets.reset(anyString(), anyString())).thenReturn(account(Account.STATUS_ACTIVE));
    mvc.perform(post("/api/v1/auth/reset").contentType(JSON)
        .content("{\"token\":\"t\",\"newPassword\":\"NewPassw0rd\"}")).andExpect(status().isOk());
  }

  @Test
  void profileAndPasswordChangeNeedASignedInUser() throws Exception {
    mvc.perform(put("/api/v1/me").contentType(JSON).content("{\"fullName\":\"A\"}")).andExpect(status().isUnauthorized());
    mvc.perform(put("/api/v1/auth/change-password").contentType(JSON)
        .content("{\"currentPassword\":\"a\",\"newPassword\":\"b\"}")).andExpect(status().isUnauthorized());

    when(self.updateProfile(any(), anyString(), any())).thenReturn(account(Account.STATUS_ACTIVE));
    mvc.perform(put("/api/v1/me").header("Authorization", bearer(Account.ROLE_STAFF)).contentType(JSON)
        .content("{\"fullName\":\"A\"}")).andExpect(status().isOk());
    mvc.perform(put("/api/v1/me").header("Authorization", bearer(Account.ROLE_STAFF)).contentType(JSON)
        .content("{\"fullName\":\"A\",\"email\":\"x@y.z\"}")).andExpect(status().isUnprocessableEntity());
  }
}
