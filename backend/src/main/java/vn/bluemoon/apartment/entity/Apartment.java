package vn.bluemoon.apartment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.common.id.UuidV7Generated;
import vn.bluemoon.common.security.CurrentActor;

@Entity
@Table(name = "apartment")
public class Apartment {

  @Id
  @UuidV7Generated
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "code", nullable = false, length = 32, unique = true)
  private String code;

  @Column(name = "floor", nullable = false)
  private short floor;

  @Column(name = "area_square_meters", nullable = false, precision = 10, scale = 2)
  private BigDecimal areaSquareMeters;

  @Column(name = "retired_at")
  private Instant retiredAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  @Column(name = "updated_by")
  private UUID updatedBy;

  protected Apartment() {
    // JPA constructor
  }

  public Apartment(String code, short floor, BigDecimal areaSquareMeters) {
    this.code = normalizeCode(code);
    this.floor = floor;
    this.areaSquareMeters = areaSquareMeters;
  }

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    this.createdAt = now;
    this.updatedAt = now;
    UUID actor = CurrentActor.accountIdOrNull();
    if (this.createdBy == null) this.createdBy = actor;
    if (this.updatedBy == null) this.updatedBy = actor;
  }

  @PreUpdate
  void onUpdate() {
    this.updatedAt = Instant.now();
    UUID actor = CurrentActor.accountIdOrNull();
    if (actor != null) this.updatedBy = actor;
  }

  public static String normalizeCode(String raw) {
    return raw == null ? null : raw.trim().toUpperCase(java.util.Locale.ROOT);
  }

  public boolean isRetired() {
    return retiredAt != null;
  }

  public void retire() {
    this.retiredAt = Instant.now();
  }

  public void restore() {
    this.retiredAt = null;
  }

  public void updateDetails(String newCode, short newFloor, BigDecimal newArea) {
    this.code = normalizeCode(newCode);
    this.floor = newFloor;
    this.areaSquareMeters = newArea;
  }

  public UUID getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public short getFloor() {
    return floor;
  }

  public BigDecimal getAreaSquareMeters() {
    return areaSquareMeters;
  }

  public Instant getRetiredAt() {
    return retiredAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public UUID getCreatedBy() {
    return createdBy;
  }

  public UUID getUpdatedBy() {
    return updatedBy;
  }
}