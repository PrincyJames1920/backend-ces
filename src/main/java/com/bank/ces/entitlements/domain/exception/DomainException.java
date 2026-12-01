package com.bank.ces.entitlements.domain.exception;

/** Base exception for domain rule and security violations. */
public abstract class DomainException extends RuntimeException {

  private final String code;

  /**
   * Constructs a domain exception with a stable error code and message.
   *
   * @param code stable machine-readable error code
   * @param message human-readable detail message
   */
  protected DomainException(String code, String message) {
    super(message);
    this.code = code;
  }

  /**
   * Returns the stable error code associated with this exception.
   *
   * @return error code
   */
  public String getCode() {
    return code;
  }
}
