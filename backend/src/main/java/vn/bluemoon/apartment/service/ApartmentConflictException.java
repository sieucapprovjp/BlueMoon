package vn.bluemoon.apartment.service;

public class ApartmentConflictException extends RuntimeException {
  public ApartmentConflictException(String message) {
    super(message);
  }
}