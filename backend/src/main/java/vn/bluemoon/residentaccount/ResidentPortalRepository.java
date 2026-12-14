package vn.bluemoon.residentaccount;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ResidentPortalRepository {
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private final JdbcTemplate jdbc;

  public ResidentPortalRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public ResidentPortalResponse read(UUID residentAccountId) {
    LocalDate today = LocalDate.now(BUILDING_ZONE);
    HouseholdRow household = jdbc.query("""
        SELECT h.id, hp.full_name AS head_name, a.code AS apartment_code, occ.occupancy_type
        FROM resident_account ra
        JOIN household h ON h.id = ra.household_id
        JOIN household_head_term ht ON ht.id = ra.head_term_id
            AND ht.household_id = ra.household_id AND ht.person_id = ra.representative_person_id
            AND ht.valid_period @> CAST(? AS date)
        JOIN person hp ON hp.id = ht.person_id AND hp.email = ra.email
        LEFT JOIN household_occupancy occ ON occ.household_id = h.id
            AND occ.valid_period @> CAST(? AS date)
        LEFT JOIN apartment a ON a.id = occ.apartment_id
        WHERE ra.id = ? AND ra.status = 'ACTIVE' AND h.closed_at IS NULL
        """, (rs, row) -> new HouseholdRow(rs.getObject("id", UUID.class), rs.getString("head_name"),
        rs.getString("apartment_code"), rs.getString("occupancy_type")), today, today, residentAccountId)
        .stream().findFirst().orElseThrow(() -> new ResidentAccountException(
            org.springframework.http.HttpStatus.FORBIDDEN, "ACCESS_DENIED",
            "The resident account no longer represents the current household head."));

    List<ResidentPortalResponse.Member> members = jdbc.query("""
        SELECT p.id, p.full_name,
               EXISTS (SELECT 1 FROM household_head_term ht
                       WHERE ht.household_id = hm.household_id AND ht.person_id = hm.person_id
                         AND ht.valid_period @> CAST(? AS date)) AS current_head
        FROM household_membership hm
        JOIN person p ON p.id = hm.person_id
        WHERE hm.household_id = ? AND hm.valid_period @> CAST(? AS date)
        ORDER BY current_head DESC, p.full_name, p.id
        """, (rs, row) -> new ResidentPortalResponse.Member(rs.getObject("id", UUID.class),
        rs.getString("full_name"), rs.getBoolean("current_head")), today, household.id(), today);

    List<ResidentPortalResponse.MandatoryFee> fees = jdbc.query("""
        SELECT to_char(b.billing_month, 'YYYY-MM') AS billing_month, b.due_date, c.fee_code, c.amount_due,
               COALESCE(SUM(pa.amount) FILTER (WHERE pr.id IS NOT NULL AND rev.id IS NULL), 0)::bigint
                 AS amount_collected
        FROM resident_account ra
        JOIN household_occupancy occ ON occ.household_id = ra.household_id
        JOIN mandatory_charge c ON c.apartment_id = occ.apartment_id AND c.lifecycle_status = 'ACTIVE'
        JOIN billing_cycle b ON b.id = c.billing_cycle_id AND occ.valid_period @> b.billing_month
        LEFT JOIN payment_allocation pa ON pa.mandatory_charge_id = c.id
        LEFT JOIN payment_receipt pr ON pr.id = pa.payment_receipt_id
        LEFT JOIN payment_receipt_reversal rev ON rev.payment_receipt_id = pr.id
        WHERE ra.id = ?
        GROUP BY b.billing_month, b.due_date, c.fee_code, c.amount_due
        ORDER BY b.billing_month DESC, c.fee_code
        """, (rs, row) -> fee(rs), residentAccountId);

    List<ResidentPortalResponse.Contribution> contributions = jdbc.query("""
        SELECT cr.receipt_number, cc.name AS campaign_name, cr.amount, cr.paid_at
        FROM resident_account ra
        JOIN household_occupancy occ ON occ.household_id = ra.household_id
        JOIN contribution_receipt cr ON cr.household_occupancy_id = occ.id
        JOIN contribution_campaign cc ON cc.id = cr.contribution_campaign_id
        LEFT JOIN contribution_receipt_reversal rev ON rev.contribution_receipt_id = cr.id
        WHERE ra.id = ? AND rev.id IS NULL
        ORDER BY cr.paid_at DESC, cr.id DESC
        """, (rs, row) -> new ResidentPortalResponse.Contribution(rs.getString("receipt_number"),
        rs.getString("campaign_name"), rs.getLong("amount"), rs.getTimestamp("paid_at").toInstant()),
        residentAccountId);

    return new ResidentPortalResponse(household.id(), household.headName(), household.apartmentCode(),
        household.occupancyType(), members, fees, contributions);
  }

  private static ResidentPortalResponse.MandatoryFee fee(ResultSet rs) throws SQLException {
    long due = rs.getLong("amount_due");
    long collected = rs.getLong("amount_collected");
    long outstanding = Math.max(0, due - collected);
    String status = outstanding == 0 ? "PAID"
        : rs.getDate("due_date").toLocalDate().isBefore(LocalDate.now(BUILDING_ZONE)) ? "OVERDUE"
        : collected > 0 ? "PARTIALLY_PAID" : "UNPAID";
    return new ResidentPortalResponse.MandatoryFee(rs.getString("billing_month"),
        rs.getDate("due_date").toLocalDate(), rs.getString("fee_code"), due, collected, outstanding, status);
  }

  /** Active parking and utility charges of the apartments the account's household occupies in each month. */
  public ResidentChargesResponse readCharges(UUID residentAccountId) {
    LocalDate today = LocalDate.now(BUILDING_ZONE);
    UUID householdId = jdbc.query("""
        SELECT h.id FROM resident_account ra
        JOIN household h ON h.id = ra.household_id
        JOIN household_head_term ht ON ht.id = ra.head_term_id
            AND ht.household_id = ra.household_id AND ht.person_id = ra.representative_person_id
            AND ht.valid_period @> CAST(? AS date)
        WHERE ra.id = ? AND ra.status = 'ACTIVE' AND h.closed_at IS NULL
        """, (rs, row) -> rs.getObject("id", UUID.class), today, residentAccountId)
        .stream().findFirst().orElseThrow(() -> new ResidentAccountException(
            org.springframework.http.HttpStatus.FORBIDDEN, "ACCESS_DENIED",
            "The resident account no longer represents the current household head."));
    List<ResidentChargesResponse.Item> parking = jdbc.query("""
        SELECT c.billing_month AS service_month, c.due_date, c.apartment_id, a.code AS apartment_code,
               c.vehicle_type, c.plate_number, c.amount_due,
               COALESCE(SUM(pa.amount) FILTER (WHERE pr.id IS NOT NULL AND rev.id IS NULL), 0)::bigint
                 AS amount_collected
        FROM household_occupancy occ
        JOIN parking_charge c ON c.apartment_id = occ.apartment_id AND c.lifecycle_status = 'ACTIVE'
            AND occ.valid_period @> c.billing_month
        JOIN apartment a ON a.id = c.apartment_id
        LEFT JOIN payment_allocation pa ON pa.parking_charge_id = c.id
        LEFT JOIN payment_receipt pr ON pr.id = pa.payment_receipt_id
        LEFT JOIN payment_receipt_reversal rev ON rev.payment_receipt_id = pr.id
        WHERE occ.household_id = ?
        GROUP BY c.id, a.code
        ORDER BY c.billing_month DESC, a.code, c.plate_number, c.id
        """, (rs, row) -> {
          long due = rs.getLong("amount_due");
          long collected = rs.getLong("amount_collected");
          return new ResidentChargesResponse.Item("PARKING", rs.getObject("service_month", LocalDate.class),
              rs.getObject("apartment_id", UUID.class), rs.getString("apartment_code"),
              rs.getString("vehicle_type"), rs.getString("plate_number"), null, null, due, collected,
              Math.max(0, due - collected),
              settlement(due, collected, rs.getObject("due_date", LocalDate.class)), true);
        }, householdId);
    List<ResidentChargesResponse.Item> utility = jdbc.query("""
        SELECT c.service_month, c.apartment_id, a.code AS apartment_code, c.utility_type, c.provider,
               c.amount_due,
               COALESCE(SUM(pa.amount) FILTER (WHERE pr.id IS NOT NULL AND rev.id IS NULL), 0)::bigint
                 AS amount_collected
        FROM household_occupancy occ
        JOIN utility_charge c ON c.apartment_id = occ.apartment_id AND c.lifecycle_status = 'ACTIVE'
            AND occ.valid_period @> c.service_month
        JOIN apartment a ON a.id = c.apartment_id
        LEFT JOIN payment_allocation pa ON pa.utility_charge_id = c.id
        LEFT JOIN payment_receipt pr ON pr.id = pa.payment_receipt_id
        LEFT JOIN payment_receipt_reversal rev ON rev.payment_receipt_id = pr.id
        WHERE occ.household_id = ?
        GROUP BY c.id, a.code
        ORDER BY c.service_month DESC, a.code, c.utility_type, c.id
        """, (rs, row) -> {
          long due = rs.getLong("amount_due");
          long collected = rs.getLong("amount_collected");
          return new ResidentChargesResponse.Item("UTILITY", rs.getObject("service_month", LocalDate.class),
              rs.getObject("apartment_id", UUID.class), rs.getString("apartment_code"), null, null,
              rs.getString("utility_type"), rs.getString("provider"), due, collected,
              Math.max(0, due - collected), settlement(due, collected, null), true);
        }, householdId);
    return new ResidentChargesResponse(householdId, parking, utility);
  }

  /** A charge without a due date (utility) is never overdue. */
  private static String settlement(long due, long collected, LocalDate dueDate) {
    long outstanding = Math.max(0, due - collected);
    return outstanding == 0 ? "PAID"
        : dueDate != null && dueDate.isBefore(LocalDate.now(BUILDING_ZONE)) ? "OVERDUE"
        : collected > 0 ? "PARTIALLY_PAID" : "UNPAID";
  }

  private record HouseholdRow(UUID id, String headName, String apartmentCode, String occupancyType) {}
}
