package com.bank.ces.entitlements.domain.exception;

/** Raised when attempting to create an entitlement with a duplicate natural key. */
public class DuplicateEntitlementException extends DomainException {

  /**
   * Constructs a duplicate entitlement exception with the given detail message.
   *
   * @param message detail message describing the duplicate key
   */
  public DuplicateEntitlementException(String message) {
    super("DUPLICATE_ENTITLEMENT", message);
  }
}
