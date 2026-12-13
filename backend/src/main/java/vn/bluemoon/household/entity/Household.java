package vn.bluemoon.household.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.common.id.UuidV7Generated;

@Entity
@Table(name = "household")
public class Household {

  @Id
  @UuidV7Generated
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "closed_at")
  private Instant closedAt;

  @Column(name = "close_reason", columnDefinition = "TEXT")
  private String closeReason;

  @NotNull
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @NotNull
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "created_by")
  private UUID createdBy;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @PrePersist
  protected void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    if (updatedAt == null) updatedAt = now;
  }

  @PreUpdate
  protected void onUpdate() {
    updatedAt = Instant.now();
  }

  public void close(String reason) {
    if (this.closedAt != null) {
      throw new IllegalStateException("Household is already closed.");
    }
    this.closedAt = Instant.now();
    this.closeReason = reason;
  }

  public boolean isClosed() { return closedAt != null; }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }
  public Instant getClosedAt() { return closedAt; }
  public String getCloseReason() { return closeReason; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
  public UUID getCreatedBy() { return createdBy; }
  public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
  public UUID getUpdatedBy() { return updatedBy; }
  public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
}