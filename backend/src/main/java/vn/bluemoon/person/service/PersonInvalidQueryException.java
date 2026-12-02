package vn.bluemoon.person.service;

public class PersonInvalidQueryException extends RuntimeException {
  public PersonInvalidQueryException(String message) {
    super(message);
  }
}
