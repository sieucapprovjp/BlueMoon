package vn.bluemoon.fee.billing.reference;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lane E read-only bridge over the approved V2 apartment tables. It imports no apartment
 * entity or repository; replace it when lane B publishes a reference service.
 */
@Repository
public class ApartmentBillingReferenceRepository {
  private static final String COLUMNS =
      "SELECT a.id, a.code, a.area_square_meters, o.owner_person_id\n";

  private final JdbcTemplate jdbc;

  public ApartmentBillingReferenceRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public List<BillingSubject> nonRetiredOn(LocalDate date) {
    return jdbc.query(COLUMNS + """
        FROM apartment a
        LEFT JOIN apartment_ownership o
          ON o.apartment_id = a.id AND o.valid_period @> CAST(? AS date)
        WHERE a.retired_at IS NULL
        ORDER BY a.code ASC, a.id ASC
        """, this::map, date);
  }

  public Optional<BillingSubject> subject(UUID apartmentId, LocalDate date) {
    return jdbc.query(COLUMNS + """
        FROM apartment a
        LEFT JOIN apartment_ownership o
          ON o.apartment_id = a.id AND o.valid_period @> CAST(? AS date)
        WHERE a.id = ?
        """, this::map, date, apartmentId).stream().findFirst();
  }

  public boolean lockApartment(UUID apartmentId) {
    return !jdbc.queryForList(
        "SELECT id FROM apartment WHERE id = ? FOR KEY SHARE", UUID.class, apartmentId).isEmpty();
  }

  private BillingSubject map(ResultSet rs, int row) throws SQLException {
    return new BillingSubject(
        rs.getObject("id", UUID.class),
        rs.getString("code"),
        rs.getObject("area_square_meters", BigDecimal.class),
        rs.getObject("owner_person_id", UUID.class));
  }
}
