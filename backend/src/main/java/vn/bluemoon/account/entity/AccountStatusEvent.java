package vn.bluemoon.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.common.id.UuidV7Generated;

@Entity
@Table(name = "account_status_event")
public class AccountStatusEvent {

  @Id
  @UuidV7Generated
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @NotNull
  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @Column(name = "from_status", length = 32)
  private String fromStatus;

  @NotBlank
  @Column(name = "to_status", nullable = false, length = 32)
  private String toStatus;

  @Column(name = "reason", columnDefinition = "TEXT")
  private String reason;

  @NotNull
  @Column(name = "changed_at", nullable = false)
  private Instant changedAt;

  @Column(name = "changed_by_account_id")
  private UUID changedByAccountId;

  public AccountStatusEvent() {}

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }
  public UUID getAccountId() { return accountId; }
  public void setAccountId(UUID accountId) { this.accountId = accountId; }
  public String getFromStatus() { return fromStatus; }
  public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
  public String getToStatus() { return toStatus; }
  public void setToStatus(String toStatus) { this.toStatus = toStatus; }
  public String getReason() { return reason; }
  public void setReason(String reason) { this.reason = reason; }
  public Instant getChangedAt() { return changedAt; }
  public void setChangedAt(Instant changedAt) { this.changedAt = changedAt; }
  public UUID getChangedByAccountId() { return changedByAccountId; }
  public void setChangedByAccountId(UUID changedByAccountId) { this.changedByAccountId = changedByAccountId; }
}
