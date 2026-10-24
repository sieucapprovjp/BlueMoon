package vn.bluemoon.apartment.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.bluemoon.apartment.entity.Apartment;

public interface ApartmentRepository
    extends JpaRepository<Apartment, UUID>, JpaSpecificationExecutor<Apartment> {

  boolean existsByCode(String code);
}