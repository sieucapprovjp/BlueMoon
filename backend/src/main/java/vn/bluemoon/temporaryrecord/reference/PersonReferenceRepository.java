package vn.bluemoon.temporaryrecord.reference;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PersonReferenceRepository {
  private final JdbcTemplate jdbc;

  public PersonReferenceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

  public boolean lockPerson(UUID id) {
    return !jdbc.queryForList("SELECT id FROM person WHERE id = ? FOR KEY SHARE", UUID.class, id).isEmpty();
  }
}
