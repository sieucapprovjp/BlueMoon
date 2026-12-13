package vn.bluemoon.auth.exception;

public class ReuseDetectedException extends RuntimeException {
  public ReuseDetectedException() {
    super("Refresh token reuse detected. All sessions in the token family have been revoked.");
  }
}
