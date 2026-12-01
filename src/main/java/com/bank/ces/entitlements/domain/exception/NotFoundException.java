package com.bank.ces.entitlements.domain.exception;

/** Raised when a requested domain resource cannot be found. */
public class NotFoundException extends DomainException {

  /**
   * Constructs a not-found exception with the given detail message.
   *
   * @param message detail message
   */
  public NotFoundException(String message) {
    super("NOT_FOUND", message);
  }
}
