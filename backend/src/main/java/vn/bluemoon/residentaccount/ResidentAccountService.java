package vn.bluemoon.residentaccount;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.activation.service.ActivationTokenService;
import vn.bluemoon.residentaccount.ResidentAccountRepository.HouseholdHead;
import vn.bluemoon.residentaccount.ResidentAccountRepository.ResidentAccount;

@Service
public class ResidentAccountService {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private final ResidentAccountRepository repository;
  private final PasswordEncoder passwordEncoder;

  public ResidentAccountService(ResidentAccountRepository repository, PasswordEncoder passwordEncoder) {
    this.repository = repository;
    this.passwordEncoder = passwordEncoder;
  }

  @Transactional(readOnly = true)
  public ResidentAccountStatusResponse status(UUID householdId) {
    return repository.householdStatus(householdId, today());
  }

  @Transactional
  public IssuedInvitation issueInvitation(UUID householdId, UUID actorId) {
    if (!repository.lockHousehold(householdId)) {
      throw new ResidentAccountException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "The household does not exist.");
    }
    HouseholdHead head = repository.findCurrentHead(householdId, today())
        .orElseThrow(() -> new ResidentAccountException(HttpStatus.CONFLICT, "DATA_CONFLICT",
            "The household has no current head to invite."));
    if (head.email() == null || head.email().isBlank()) {
      throw new ResidentAccountException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED",
          "The current household head needs an email address before receiving an invitation.");
    }

    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    ResidentAccount account = repository.lockByHousehold(householdId).orElse(null);
    if (account != null && "ACTIVE".equals(account.status())
        && account.headTermId().equals(head.headTermId())
        && account.personId().equals(head.personId())
        && account.email().equals(head.email())) {
      throw new ResidentAccountException(HttpStatus.CONFLICT, "DATA_CONFLICT",
          "The current household head already has an active resident account.");
    }

    UUID accountId;
    try {
      if (account == null) {
        accountId = repository.insert(head, actorId);
      } else {
        accountId = account.id();
        repository.prepareReplacement(accountId, head, actorId);
      }
    } catch (DataIntegrityViolationException exception) {
      throw new ResidentAccountException(HttpStatus.CONFLICT, "DATA_CONFLICT",
          "This email address is already assigned to another resident account.");
    }
    repository.invalidateTokens(accountId, now);
    repository.revokeSessions(accountId, now, "RESIDENT_INVITATION_REISSUED");

    String rawToken = ActivationTokenService.generateSecureToken();
    repository.insertActivationToken(accountId, ActivationTokenService.hashToken(rawToken), now,
        now.plus(24, ChronoUnit.HOURS), actorId);
    return new IssuedInvitation(accountId, head.email(), head.fullName(), rawToken);
  }

  @Transactional
  public ResidentAccountResponse activate(UUID accountId, String rawToken, String newPassword) {
    ResidentAccount account = repository.lockById(accountId)
        .orElseThrow(() -> new ResidentAccountException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND",
            "The resident account does not exist."));
    if (!"PENDING_ACTIVATION".equals(account.status())) {
      throw new ResidentAccountException(HttpStatus.CONFLICT, "DATA_CONFLICT",
          "The resident account is already activated or disabled.");
    }
    if (!repository.isCurrentRepresentative(accountId, today())) {
      throw new ResidentAccountException(HttpStatus.CONFLICT, "DATA_CONFLICT",
          "The household head changed. Ask staff to send a new invitation.");
    }
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    ResidentAccountRepository.ActivationToken token =
        repository.lockActivationToken(accountId, ActivationTokenService.hashToken(rawToken))
            .filter(value -> value.usedAt() == null && value.invalidatedAt() == null
                && value.expiresAt().isAfter(now))
            .orElseThrow(() -> new ResidentAccountException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "The activation link is invalid or expired."));
    if (!vn.bluemoon.auth.PasswordPolicy.isValid(newPassword)) {
      throw new ResidentAccountException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED",
          "The password must have at least 8 characters with an uppercase letter, a lowercase letter, and a digit.");
    }
    repository.useActivationToken(token.id(), now);
    repository.activate(accountId, passwordEncoder.encode(newPassword), now);
    return new ResidentAccountResponse(account.id(), account.email(),
        repository.findCurrentHead(account.householdId(), today()).map(HouseholdHead::fullName).orElse(""),
        "ACTIVE", now);
  }

  private static LocalDate today() {
    return LocalDate.now(BUILDING_ZONE);
  }

  public record IssuedInvitation(UUID accountId, String email, String representativeName, String rawToken) {}
}
