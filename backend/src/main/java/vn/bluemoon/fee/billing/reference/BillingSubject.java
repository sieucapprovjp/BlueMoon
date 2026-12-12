package vn.bluemoon.fee.billing.reference;

import java.math.BigDecimal;
import java.util.UUID;

/** Read-only apartment snapshot consumed by E2 billing; never an apartment entity. */
public record BillingSubject(
    UUID apartmentId,
    String code,
    BigDecimal areaSquareMeters,
    UUID ownerPersonId) {

  public boolean ownerless() {
    return ownerPersonId == null;
  }
}
