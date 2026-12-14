package vn.bluemoon.residentaccount;

import jakarta.validation.Valid;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.activation.service.ActivationEmailAdapter;
import vn.bluemoon.common.security.CurrentActor;

@RestController
@RequestMapping("/api/v1")
public class ResidentAccountController {
  private static final Logger LOG = LoggerFactory.getLogger(ResidentAccountController.class);
  private final ResidentAccountService service;
  private final ActivationEmailAdapter email;

  public ResidentAccountController(ResidentAccountService service, ActivationEmailAdapter email) {
    this.service = service;
    this.email = email;
  }

  @GetMapping("/households/{householdId}/resident-account")
  public ResidentAccountStatusResponse status(@PathVariable UUID householdId) {
    return service.status(householdId);
  }

  @PostMapping("/households/{householdId}/resident-account/invitation")
  @ResponseStatus(HttpStatus.CREATED)
  public ResidentAccountInvitationResponse invite(@PathVariable UUID householdId) {
    ResidentAccountService.IssuedInvitation issued =
        service.issueInvitation(householdId, CurrentActor.accountIdOrNull());
    boolean sent = send(issued);
    return new ResidentAccountInvitationResponse(householdId, issued.email(), "PENDING_ACTIVATION", sent);
  }

  @PostMapping("/resident/accounts/{id}/activate")
  public ResidentAccountResponse activate(@PathVariable UUID id,
      @Valid @RequestBody ResidentAccountActivationRequest request) {
    return service.activate(id, request.token, request.newPassword);
  }

  private boolean send(ResidentAccountService.IssuedInvitation issued) {
    try {
      boolean sent = email.sendResidentActivationEmail(issued.accountId(), issued.email(), issued.rawToken());
      if (!sent) LOG.warn("Resident activation email not sent for residentAccountId={}; account remains pending",
          issued.accountId());
      return sent;
    } catch (RuntimeException exception) {
      LOG.warn("Resident activation email failed for residentAccountId={} (cause: {})", issued.accountId(),
          exception.getClass().getSimpleName());
      return false;
    }
  }
}
