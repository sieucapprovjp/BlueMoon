package vn.bluemoon.residentaccount;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.auth.LoginRequest;
import vn.bluemoon.auth.RefreshRequest;
import vn.bluemoon.auth.TokenPair;
import vn.bluemoon.common.security.AuthenticatedResident;

@RestController
@RequestMapping("/api/v1/resident")
public class ResidentAuthController {
  private final ResidentAuthService auth;
  private final ResidentPortalService portal;

  public ResidentAuthController(ResidentAuthService auth, ResidentPortalService portal) {
    this.auth = auth;
    this.portal = portal;
  }

  @PostMapping("/auth")
  public TokenPair login(@jakarta.validation.Valid @RequestBody LoginRequest request) {
    return auth.login(request.email, request.password);
  }

  @PostMapping("/auth/refresh")
  public TokenPair refresh(@jakarta.validation.Valid @RequestBody RefreshRequest request) {
    return auth.refresh(request.refreshToken).orElseThrow(() -> new ResidentAccountException(
        HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "The refresh token is invalid or expired."));
  }

  @PostMapping("/auth/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(Authentication authentication) {
    AuthenticatedResident principal = (AuthenticatedResident) authentication.getPrincipal();
    auth.logout(principal.residentAccountId(), principal.sessionId());
  }

  @GetMapping("/portal")
  public ResidentPortalResponse portal(Authentication authentication) {
    UUID id = ((AuthenticatedResident) authentication.getPrincipal()).residentAccountId();
    return portal.getPortal(id);
  }

  @GetMapping("/charges")
  public ResidentChargesResponse charges(Authentication authentication) {
    UUID id = ((AuthenticatedResident) authentication.getPrincipal()).residentAccountId();
    return portal.getCharges(id);
  }
}
