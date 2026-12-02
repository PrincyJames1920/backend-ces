package com.bank.ces.entitlements.domain.exception;

/** Raised when a user lacks authorization for a requested client scope. */
public class ForbiddenClientException extends DomainException {

  /**
   * Constructs a forbidden client exception with the given detail message.
   *
   * @param message detail message describing the authorization violation
   */
  public ForbiddenClientException(String message) {
    super("FORBIDDEN_CLIENT", message);
  }
}
