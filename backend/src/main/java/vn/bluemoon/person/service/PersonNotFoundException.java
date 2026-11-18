package vn.bluemoon.person.service;

import java.util.UUID;

public class PersonNotFoundException extends RuntimeException {
    public PersonNotFoundException(UUID id) {
        super("Person not found with id: " + id);
    }
}