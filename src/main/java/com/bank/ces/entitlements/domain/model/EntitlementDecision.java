package com.bank.ces.entitlements.domain.model;

/** Immutable outcome produced by the entitlement decision engine. */
public record EntitlementDecision(boolean allowed, String reasonCode, String message) {}
