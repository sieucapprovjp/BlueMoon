package vn.bluemoon.residentaccount;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ResidentAccountRepository {
  public record HouseholdHead(UUID householdId, UUID headTermId, UUID personId, String fullName, String email) {}
  public record ResidentAccount(UUID id, UUID householdId, UUID headTermId, UUID personId, String email,
      String passwordHash, String status) {}
  public record ActivationToken(UUID id, Instant expiresAt, Instant usedAt, Instant invalidatedAt) {}
  public record Credentials(UUID id, String email, String passwordHash, String status) {}

  private final JdbcTemplate jdbc;

  public ResidentAccountRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean lockHousehold(UUID householdId) {
    return jdbc.query("SELECT closed_at IS NULL FROM household WHERE id = ? FOR NO KEY UPDATE",
        (rs, row) -> rs.getBoolean(1), householdId).stream().findFirst().orElse(false);
  }

  public Optional<HouseholdHead> findCurrentHead(UUID householdId, LocalDate today) {
    return jdbc.query("""
        SELECT h.id, ht.id AS head_term_id, p.id AS person_id, p.full_name, p.email
        FROM household h
        JOIN household_head_term ht ON ht.household_id = h.id AND ht.valid_period @> CAST(? AS date)
        JOIN person p ON p.id = ht.person_id
        WHERE h.id = ? AND h.closed_at IS NULL
        """, (rs, row) -> new HouseholdHead(rs.getObject("id", UUID.class),
        rs.getObject("head_term_id", UUID.class), rs.getObject("person_id", UUID.class),
        rs.getString("full_name"), rs.getString("email")), today, householdId).stream().findFirst();
  }

  public Optional<ResidentAccount> lockByHousehold(UUID householdId) {
    return jdbc.query("""
        SELECT id, household_id, head_term_id, representative_person_id, email, password_hash, status
        FROM resident_account WHERE household_id = ? FOR UPDATE
        """, (rs, row) -> account(rs), householdId).stream().findFirst();
  }

  public Optional<ResidentAccount> findByHousehold(UUID householdId) {
    return jdbc.query("""
        SELECT id, household_id, head_term_id, representative_person_id, email, password_hash, status
        FROM resident_account WHERE household_id = ?
        """, (rs, row) -> account(rs), householdId).stream().findFirst();
  }

  public Optional<ResidentAccount> lockById(UUID id) {
    return jdbc.query("""
        SELECT id, household_id, head_term_id, representative_person_id, email, password_hash, status
        FROM resident_account WHERE id = ? FOR UPDATE
        """, (rs, row) -> account(rs), id).stream().findFirst();
  }

  public UUID insert(HouseholdHead head, UUID actor) {
    return jdbc.queryForObject("""
        INSERT INTO resident_account
            (household_id, head_term_id, representative_person_id, email, status, created_by, updated_by)
        VALUES (?, ?, ?, ?, 'PENDING_ACTIVATION', ?, ?)
        RETURNING id
        """, UUID.class, head.householdId(), head.headTermId(), head.personId(), head.email(), actor, actor);
  }

  public void prepareReplacement(UUID accountId, HouseholdHead head, UUID actor) {
    jdbc.update("""
        UPDATE resident_account
        SET head_term_id = ?, representative_person_id = ?, email = ?, password_hash = NULL,
            status = 'PENDING_ACTIVATION', activated_at = NULL, updated_at = statement_timestamp(), updated_by = ?
        WHERE id = ?
        """, head.headTermId(), head.personId(), head.email(), actor, accountId);
  }

  public void invalidateTokens(UUID accountId, Instant now) {
    jdbc.update("""
        UPDATE resident_account_activation_token SET invalidated_at = ?
        WHERE resident_account_id = ? AND used_at IS NULL AND invalidated_at IS NULL
        """, Timestamp.from(now), accountId);
  }

  public void revokeSessions(UUID accountId, Instant now, String reason) {
    jdbc.update("""
        UPDATE resident_refresh_session SET revoked_at = ?, revocation_reason = ?
        WHERE resident_account_id = ? AND revoked_at IS NULL
        """, Timestamp.from(now), reason, accountId);
  }

  public void insertActivationToken(UUID accountId, byte[] tokenHash, Instant issuedAt, Instant expiresAt,
      UUID actor) {
    jdbc.update("""
        INSERT INTO resident_account_activation_token
            (resident_account_id, token_hash, issued_at, expires_at, created_by)
        VALUES (?, ?, ?, ?, ?)
        """, accountId, tokenHash, Timestamp.from(issuedAt), Timestamp.from(expiresAt), actor);
  }

  public Optional<ActivationToken> lockActivationToken(UUID accountId, byte[] tokenHash) {
    return jdbc.query("""
        SELECT id, expires_at, used_at, invalidated_at
        FROM resident_account_activation_token
        WHERE resident_account_id = ? AND token_hash = ? FOR UPDATE
        """, (rs, row) -> new ActivationToken(rs.getObject("id", UUID.class),
        rs.getTimestamp("expires_at").toInstant(),
        rs.getTimestamp("used_at") == null ? null : rs.getTimestamp("used_at").toInstant(),
        rs.getTimestamp("invalidated_at") == null ? null : rs.getTimestamp("invalidated_at").toInstant()),
        accountId, tokenHash).stream().findFirst();
  }

  public void useActivationToken(UUID tokenId, Instant now) {
    jdbc.update("UPDATE resident_account_activation_token SET used_at = ? WHERE id = ?", Timestamp.from(now), tokenId);
  }

  public void activate(UUID accountId, String passwordHash, Instant now) {
    jdbc.update("""
        UPDATE resident_account
        SET password_hash = ?, status = 'ACTIVE', activated_at = ?, updated_at = ?
        WHERE id = ?
        """, passwordHash, Timestamp.from(now), Timestamp.from(now), accountId);
  }

  public boolean isCurrentRepresentative(UUID accountId, LocalDate today) {
    Boolean current = jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1
          FROM resident_account ra
          JOIN household h ON h.id = ra.household_id AND h.closed_at IS NULL
          JOIN household_head_term ht ON ht.id = ra.head_term_id
              AND ht.household_id = ra.household_id
              AND ht.person_id = ra.representative_person_id
              AND ht.valid_period @> CAST(? AS date)
          JOIN person p ON p.id = ra.representative_person_id AND p.email = ra.email
          WHERE ra.id = ?
        )
        """, Boolean.class, today, accountId);
    return Boolean.TRUE.equals(current);
  }

  public boolean isActiveAccount(UUID accountId, LocalDate today) {
    Boolean active = jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1
          FROM resident_account ra
          JOIN household h ON h.id = ra.household_id AND h.closed_at IS NULL
          JOIN household_head_term ht ON ht.id = ra.head_term_id
              AND ht.household_id = ra.household_id
              AND ht.person_id = ra.representative_person_id
              AND ht.valid_period @> CAST(? AS date)
          JOIN person p ON p.id = ra.representative_person_id AND p.email = ra.email
          WHERE ra.id = ? AND ra.status = 'ACTIVE'
        )
        """, Boolean.class, today, accountId);
    return Boolean.TRUE.equals(active);
  }

  public Optional<Credentials> findCredentials(String email, LocalDate today) {
    return jdbc.query("""
        SELECT ra.id, ra.email, ra.password_hash, ra.status
        FROM resident_account ra
        JOIN household h ON h.id = ra.household_id AND h.closed_at IS NULL
        JOIN household_head_term ht ON ht.id = ra.head_term_id
            AND ht.household_id = ra.household_id
            AND ht.person_id = ra.representative_person_id
            AND ht.valid_period @> CAST(? AS date)
        JOIN person p ON p.id = ra.representative_person_id AND p.email = ra.email
        WHERE ra.email = ?
        """, (rs, row) -> new Credentials(rs.getObject("id", UUID.class), rs.getString("email"),
        rs.getString("password_hash"), rs.getString("status")), today, email).stream().findFirst();
  }

  public Optional<ResidentAccount> findPortalAccount(UUID accountId) {
    return jdbc.query("""
        SELECT id, household_id, head_term_id, representative_person_id, email, password_hash, status
        FROM resident_account WHERE id = ?
        """, (rs, row) -> account(rs), accountId).stream().findFirst();
  }

  public ResidentAccountStatusResponse householdStatus(UUID householdId, LocalDate today) {
    HouseholdHead head = findCurrentHead(householdId, today)
        .orElseThrow(() -> new ResidentAccountException(org.springframework.http.HttpStatus.NOT_FOUND,
            "RESOURCE_NOT_FOUND", "The household does not exist."));
    Optional<ResidentAccount> account = findByHousehold(householdId)
        .filter(row -> row.headTermId().equals(head.headTermId())
            && row.personId().equals(head.personId())
            && row.email().equals(head.email()));
    return new ResidentAccountStatusResponse(head.householdId(), head.fullName(), head.email(),
        account.map(ResidentAccount::status).orElse("NOT_INVITED"));
  }

  private static ResidentAccount account(java.sql.ResultSet rs) throws java.sql.SQLException {
    return new ResidentAccount(rs.getObject("id", UUID.class), rs.getObject("household_id", UUID.class),
        rs.getObject("head_term_id", UUID.class), rs.getObject("representative_person_id", UUID.class),
        rs.getString("email"), rs.getString("password_hash"), rs.getString("status"));
  }
}
