package vn.bluemoon.person.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import vn.bluemoon.person.entity.Person;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PersonResponse(
        UUID id,
        String fullName,
        String gender,
        String phone,
        String email,
        String nationalId,
        Instant archivedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static PersonResponse from(Person person) {
        if (person == null) {
            return null;
        }
        return new PersonResponse(
                person.getId(),
                person.getFullName(),
                person.getGender(),
                person.getPhone(),
                person.getEmail(),
                person.getNationalId(),
                person.getArchivedAt(),
                person.getCreatedAt(),
                person.getUpdatedAt()
        );
    }
}