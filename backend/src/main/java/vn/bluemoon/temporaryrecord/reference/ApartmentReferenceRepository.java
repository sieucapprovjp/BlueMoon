package vn.bluemoon.temporaryrecord.reference;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ApartmentReferenceRepository {
  private final JdbcTemplate jdbc;

  public ApartmentReferenceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

  public boolean lockApartment(UUID id) {
    return !jdbc.queryForList("SELECT id FROM apartment WHERE id = ? FOR KEY SHARE", UUID.class, id).isEmpty();
  }
}
