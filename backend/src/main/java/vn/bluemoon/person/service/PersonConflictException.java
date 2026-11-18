package vn.bluemoon.person.service;

public class PersonConflictException extends RuntimeException {
    public PersonConflictException(String message) {
        super(message);
    }
}