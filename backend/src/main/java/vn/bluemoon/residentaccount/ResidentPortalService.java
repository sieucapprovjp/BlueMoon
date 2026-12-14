package vn.bluemoon.residentaccount;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidentPortalService {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private final ResidentAccountRepository accounts;
  private final ResidentPortalRepository portal;

  public ResidentPortalService(ResidentAccountRepository accounts, ResidentPortalRepository portal) {
    this.accounts = accounts;
    this.portal = portal;
  }

  @Transactional(readOnly = true)
  public ResidentPortalResponse getPortal(UUID accountId) {
    if (!accounts.isCurrentRepresentative(accountId, LocalDate.now(BUILDING_ZONE))) {
      throw new ResidentAccountException(org.springframework.http.HttpStatus.FORBIDDEN,
          "ACCESS_DENIED", "The resident account no longer represents the current household head.");
    }
    return portal.read(accountId);
  }

  @Transactional(readOnly = true)
  public ResidentChargesResponse getCharges(UUID accountId) {
    if (!accounts.isCurrentRepresentative(accountId, LocalDate.now(BUILDING_ZONE))) {
      throw new ResidentAccountException(org.springframework.http.HttpStatus.FORBIDDEN,
          "ACCESS_DENIED", "The resident account no longer represents the current household head.");
    }
    return portal.readCharges(accountId);
  }
}
