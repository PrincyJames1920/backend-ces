package com.bank.ces.entitlements.domain.model;

/** Supported audit event categories recorded in the immutable audit trail. */
public enum AuditEventType {
  SIGN_IN,
  SIGN_OUT,
  CHECK,
  CREATE,
  EDIT
}
