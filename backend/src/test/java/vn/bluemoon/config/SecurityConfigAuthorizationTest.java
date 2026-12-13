package vn.bluemoon.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = SecurityConfigAuthorizationTest.ProbeController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = {"FRONTEND_ORIGIN=http://localhost:5173", "springdoc.api-docs.enabled=false"})
@Import({SecurityConfig.class, RequestIdFilter.class, vn.bluemoon.common.exception.ApiExceptionHandler.class,
    SecurityConfigAuthorizationTest.ProbeController.class})
class SecurityConfigAuthorizationTest {
  @Autowired MockMvc mvc;

  @Test
  void productRoutesRequireAuthenticationAndAllowStaffRoles() throws Exception {
    for (String path : new String[] {"/api/v1/apartments/probe", "/api/v1/people/probe",
        "/api/v1/households/probe", "/api/v1/temporary-absences/probe",
        "/api/v1/temporary-residences/probe", "/api/v1/fee-rates/probe",
        "/api/v1/contribution-campaigns/probe", "/api/v1/billing-cycles/probe",
        "/api/v1/mandatory-charges/probe"}) {
      mvc.perform(get(path)).andExpect(status().isUnauthorized());
      mvc.perform(get(path).with(user("staff").roles("STAFF"))).andExpect(status().isOk());
    }
    mvc.perform(get("/api/v1/households/probe").with(user("admin").roles("ACCOUNT_ADMIN")))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/apartments/probe").with(user("other").roles("OTHER")))
        .andExpect(status().isForbidden());
  }

  @Test
  void accountAdministrationIsAdminOnlyAndAuthenticationEntryPointsArePublic() throws Exception {
    mvc.perform(post("/api/v1/accounts/probe/disable").with(user("staff").roles("STAFF")))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/v1/accounts/probe/disable").with(user("admin").roles("ACCOUNT_ADMIN")))
        .andExpect(status().isOk());
    mvc.perform(post("/api/v1/auth")).andExpect(status().isNoContent());
    mvc.perform(post("/api/v1/accounts/019ac400-0000-7000-8000-000000000001/activate"))
        .andExpect(status().isNoContent());
  }

  @RestController
  static class ProbeController {
    @GetMapping({"/api/v1/apartments/probe", "/api/v1/people/probe", "/api/v1/households/probe",
        "/api/v1/temporary-absences/probe", "/api/v1/temporary-residences/probe",
        "/api/v1/fee-rates/probe", "/api/v1/contribution-campaigns/probe",
        "/api/v1/billing-cycles/probe", "/api/v1/mandatory-charges/probe"})
    @ResponseStatus(HttpStatus.OK)
    void feature() {}

    @PostMapping("/api/v1/accounts/{id}/disable")
    @ResponseStatus(HttpStatus.OK)
    void disable(@PathVariable String id) {}

    @PostMapping("/api/v1/auth")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login() {}

    @PostMapping("/api/v1/accounts/{id}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void activate(@PathVariable String id) {}
  }
}
