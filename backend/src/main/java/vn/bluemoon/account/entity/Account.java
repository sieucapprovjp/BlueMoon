package vn.bluemoon.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import vn.bluemoon.common.id.UuidV7Generated;

@Entity
@Table(name = "account")
public class Account {

  public static final String ROLE_ADMIN = "ACCOUNT_ADMIN";
  public static final String ROLE_STAFF = "STAFF";

  public static final String STATUS_PENDING_ACTIVATION = "PENDING_ACTIVATION";
  public static final String STATUS_ACTIVE = "ACTIVE";
  public static final String STATUS_DISABLED = "DISABLED";

  @Id
  @UuidV7Generated
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @NotBlank
  @Column(name = "email", nullable = false, length = 320, unique = true)
  private String email;

  @NotBlank
  @Column(name = "full_name", nullable = false, columnDefinition = "TEXT")
  private String fullName;

  @Column(name = "phone", length = 32)
  private String phone;

  @Column(name = "password_hash", columnDefinition = "TEXT")
  private String passwordHash;

  @NotBlank
  @Column(name = "role", nullable = false, length = 32)
  private String role;

  @NotBlank
  @Column(name = "status", nullable = false, length = 32)
  private String status;

  @Column(name = "activated_at")
  private Instant activatedAt;

  @NotNull
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by")
  private UUID createdBy;

  @NotNull
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @PrePersist
  protected void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) {
      createdAt = now;
    }
    if (updatedAt == null) {
      updatedAt = now;
    }
  }

  @PreUpdate
  protected void onUpdate() {
    updatedAt = Instant.now();
  }

  public static String normalizeEmail(String email) {
    if (email == null || email.isBlank()) {
      return null;
    }
    return email.trim().toLowerCase(Locale.ROOT);
  }

  public Account() {}

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }
  public String getEmail() { return email; }
  public void setEmail(String email) { this.email = normalizeEmail(email); }
  public String getFullName() { return fullName; }
  public void setFullName(String fullName) { this.fullName = fullName == null ? null : fullName.trim(); }
  public String getPhone() { return phone; }
  public void setPhone(String phone) { this.phone = phone; }
  public String getPasswordHash() { return passwordHash; }
  public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
  public String getRole() { return role; }
  public void setRole(String role) { this.role = role; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public Instant getActivatedAt() { return activatedAt; }
  public void setActivatedAt(Instant activatedAt) { this.activatedAt = activatedAt; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
  public UUID getCreatedBy() { return createdBy; }
  public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
  public UUID getUpdatedBy() { return updatedBy; }
  public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
}
