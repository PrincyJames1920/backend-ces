package com.bank.ces.entitlements.domain.exception;

/** Raised when request or query parameters fail domain validation rules. */
public class ValidationException extends DomainException {

  /**
   * Constructs a validation exception with the given detail message.
   *
   * @param message detail message describing the validation failure
   */
  public ValidationException(String message) {
    super("VALIDATION_ERROR", message);
  }
}
