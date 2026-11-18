package vn.bluemoon.person.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import vn.bluemoon.person.entity.Person;

import java.util.UUID;

@Repository
public interface PersonRepository extends JpaRepository<Person, UUID>, JpaSpecificationExecutor<Person> {

    /**
     * Check if a person with the given national ID already exists.
     * 
     * @param nationalId the national ID string to check
     * @return true if exists, false otherwise
     */
    boolean existsByNationalId(String nationalId);
}