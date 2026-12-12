package vn.bluemoon.auth;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountActivationController {
  private final AccountActivationService activation;

  public AccountActivationController(AccountActivationService activation) {
    this.activation = activation;
  }

  @PostMapping("/{id}/activate")
  public AccountResponse activate(@PathVariable UUID id, @Valid @RequestBody ActivateAccountRequest request) {
    return AccountResponse.from(activation.activate(id, request.token(), request.newPassword()));
  }
}
