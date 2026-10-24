package vn.bluemoon.apartment.service;

public class ApartmentNotFoundException extends RuntimeException {
  public ApartmentNotFoundException(String message) {
    super(message);
  }
}