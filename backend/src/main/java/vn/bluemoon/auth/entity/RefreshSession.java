package vn.bluemoon.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.common.id.UuidV7Generated;

@Entity
@Table(name = "refresh_session")
public class RefreshSession {

  @Id
  @UuidV7Generated
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @NotNull
  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @NotNull
  @Column(name = "token_family_id", nullable = false)
  private UUID tokenFamilyId;

  @NotNull
  @Column(name = "token_hash", nullable = false, columnDefinition = "bytea")
  private byte[] tokenHash;

  @Column(name = "rotated_from_id")
  private UUID rotatedFromId;

  @NotNull
  @Column(name = "issued_at", nullable = false)
  private Instant issuedAt;

  @NotNull
  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "last_used_at")
  private Instant lastUsedAt;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Column(name = "revocation_reason", length = 64)
  private String revocationReason;

  public RefreshSession() {}

  public boolean isRevoked() {
    return revokedAt != null;
  }

  public boolean isExpired(Instant now) {
    return expiresAt != null && !expiresAt.isAfter(now);
  }

  public boolean isUsable(Instant now) {
    return !isRevoked() && !isExpired(now);
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }
  public UUID getAccountId() { return accountId; }
  public void setAccountId(UUID accountId) { this.accountId = accountId; }
  public UUID getTokenFamilyId() { return tokenFamilyId; }
  public void setTokenFamilyId(UUID tokenFamilyId) { this.tokenFamilyId = tokenFamilyId; }
  public byte[] getTokenHash() { return tokenHash; }
  public void setTokenHash(byte[] tokenHash) { this.tokenHash = tokenHash; }
  public UUID getRotatedFromId() { return rotatedFromId; }
  public void setRotatedFromId(UUID rotatedFromId) { this.rotatedFromId = rotatedFromId; }
  public Instant getIssuedAt() { return issuedAt; }
  public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }
  public Instant getExpiresAt() { return expiresAt; }
  public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
  public Instant getLastUsedAt() { return lastUsedAt; }
  public void setLastUsedAt(Instant lastUsedAt) { this.lastUsedAt = lastUsedAt; }
  public Instant getRevokedAt() { return revokedAt; }
  public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
  public String getRevocationReason() { return revocationReason; }
  public void setRevocationReason(String revocationReason) { this.revocationReason = revocationReason; }
}
