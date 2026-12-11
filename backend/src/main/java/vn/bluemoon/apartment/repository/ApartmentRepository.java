package vn.bluemoon.apartment.repository;

import java.util.UUID;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.bluemoon.apartment.entity.Apartment;

public interface ApartmentRepository
    extends JpaRepository<Apartment, UUID>, JpaSpecificationExecutor<Apartment> {

  boolean existsByCode(String code);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from Apartment a where a.id = :id")
  Optional<Apartment> findLockedById(@Param("id") UUID id);
}