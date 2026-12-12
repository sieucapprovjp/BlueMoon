package vn.bluemoon.auth.admin;

import jakarta.validation.Valid;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.bluemoon.account.entity.Account;
import vn.bluemoon.activation.service.ActivationEmailAdapter;
import vn.bluemoon.auth.AccountResponse;
import vn.bluemoon.common.security.CurrentActor;

/** ACCOUNT_ADMIN-only operations. Not transactional: each service call commits before the email is sent. */
@RestController
@RequestMapping("/api/v1/accounts")
public class AccountAdminController {

  private static final Logger log = LoggerFactory.getLogger(AccountAdminController.class);

  private final AccountAdminService admin;
  private final ActivationEmailAdapter email;

  public AccountAdminController(AccountAdminService admin, ActivationEmailAdapter email) {
    this.admin = admin;
    this.email = email;
  }

  @GetMapping
  public AccountListResponse list(@RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    Page<Account> result = admin.list(page, size);
    return new AccountListResponse(result.getContent().stream().map(AccountResponse::from).toList(),
        result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public IssuedAccountResponse issue(@Valid @RequestBody StaffAccountRequest request) {
    AccountAdminService.Issued issued =
        admin.issueStaff(request.email, request.fullName, request.phone, CurrentActor.accountIdOrNull());
    return IssuedAccountResponse.of(issued.account(), send(issued));
  }

  @PostMapping("/{id}/send-replacement-activation-link")
  public IssuedAccountResponse sendReplacement(@PathVariable UUID id) {
    AccountAdminService.Issued issued = admin.issueReplacementLink(id, CurrentActor.accountIdOrNull());
    return IssuedAccountResponse.of(issued.account(), send(issued));
  }

  @PostMapping("/{id}/disable")
  public AccountResponse disable(@PathVariable UUID id, @Valid @RequestBody AccountReasonRequest request) {
    return AccountResponse.from(admin.disable(id, request.reason, CurrentActor.accountIdOrNull()));
  }

  @PostMapping("/{id}/restore")
  public AccountResponse restore(@PathVariable UUID id, @Valid @RequestBody AccountReasonRequest request) {
    return AccountResponse.from(admin.restore(id, request.reason, CurrentActor.accountIdOrNull()));
  }

  private boolean send(AccountAdminService.Issued issued) {
    try {
      boolean sent = email.sendActivationEmail(issued.account().getId(), issued.account().getEmail(),
          issued.rawToken());
      if (!sent) {
        log.warn("Activation email not sent for accountId={}; the account stays pending", issued.account().getId());
      }
      return sent;
    } catch (RuntimeException ex) {
      log.warn("Activation email failed for accountId={} (cause: {})", issued.account().getId(),
          ex.getClass().getSimpleName());
      return false;
    }
  }
}
