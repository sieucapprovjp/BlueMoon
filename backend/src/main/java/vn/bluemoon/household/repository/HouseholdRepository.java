package vn.bluemoon.household.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.bluemoon.household.entity.Household;

@Repository
public interface HouseholdRepository
    extends JpaRepository<Household, UUID>, JpaSpecificationExecutor<Household> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select h from Household h where h.id = :id")
  Optional<Household> findLockedById(@Param("id") UUID id);
}