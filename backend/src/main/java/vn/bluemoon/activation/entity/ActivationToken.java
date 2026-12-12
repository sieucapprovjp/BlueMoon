package vn.bluemoon.activation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.common.id.UuidV7Generated;

@Entity
@Table(name = "account_activation_token")
public class ActivationToken {

  @Id
  @UuidV7Generated
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @NotNull
  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @NotNull
  @Column(name = "token_hash", nullable = false, columnDefinition = "bytea")
  private byte[] tokenHash;

  @NotNull
  @Column(name = "issued_at", nullable = false)
  private Instant issuedAt;

  @NotNull
  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "used_at")
  private Instant usedAt;

  @Column(name = "invalidated_at")
  private Instant invalidatedAt;

  @Column(name = "replacement_of_id")
  private UUID replacementOfId;

  @Column(name = "created_by")
  private UUID createdBy;

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }
  public UUID getAccountId() { return accountId; }
  public void setAccountId(UUID accountId) { this.accountId = accountId; }
  public byte[] getTokenHash() { return tokenHash; }
  public void setTokenHash(byte[] tokenHash) { this.tokenHash = tokenHash; }
  public Instant getIssuedAt() { return issuedAt; }
  public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }
  public Instant getExpiresAt() { return expiresAt; }
  public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
  public Instant getUsedAt() { return usedAt; }
  public void setUsedAt(Instant usedAt) { this.usedAt = usedAt; }
  public Instant getInvalidatedAt() { return invalidatedAt; }
  public void setInvalidatedAt(Instant invalidatedAt) { this.invalidatedAt = invalidatedAt; }
  public UUID getReplacementOfId() { return replacementOfId; }
  public void setReplacementOfId(UUID replacementOfId) { this.replacementOfId = replacementOfId; }
  public UUID getCreatedBy() { return createdBy; }
  public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
}
