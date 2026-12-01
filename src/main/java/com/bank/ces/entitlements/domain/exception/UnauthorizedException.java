package com.bank.ces.entitlements.domain.exception;

/** Raised when authentication fails or a bearer session is missing or invalid. */
public class UnauthorizedException extends DomainException {

  /**
   * Constructs an unauthorized exception with the given detail message.
   *
   * @param message detail message
   */
  public UnauthorizedException(String message) {
    super("UNAUTHORIZED", message);
  }
}
