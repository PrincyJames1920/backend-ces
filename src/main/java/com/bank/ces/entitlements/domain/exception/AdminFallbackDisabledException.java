package com.bank.ces.entitlements.domain.exception;

/** Raised when administrator password login is attempted while disabled by configuration. */
public class AdminFallbackDisabledException extends DomainException {

  /** Constructs an exception indicating administrator fallback login is disabled. */
  public AdminFallbackDisabledException() {
    super("ADMIN_FALLBACK_DISABLED", "Administrator fallback login is disabled");
  }
}
