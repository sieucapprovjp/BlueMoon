package vn.bluemoon.person.repository;

import java.util.UUID;
import java.util.Optional;
import java.time.LocalDate;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import vn.bluemoon.person.entity.Person;

@Repository
public interface PersonRepository extends JpaRepository<Person, UUID>, JpaSpecificationExecutor<Person> {

  boolean existsByNationalId(String nationalId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from Person p where p.id = :id")
  Optional<Person> findLockedById(@Param("id") UUID id);

  @Query(value = """
      SELECT EXISTS (SELECT 1 FROM apartment_ownership WHERE owner_person_id = :id
        AND (upper_inf(valid_period) OR upper(valid_period) > :date))
      """, nativeQuery = true)
  boolean hasUnfinishedOwnership(@Param("id") UUID id, @Param("date") LocalDate date);
}
