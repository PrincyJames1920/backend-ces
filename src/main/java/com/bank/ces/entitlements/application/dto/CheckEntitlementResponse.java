package com.bank.ces.entitlements.application.dto;

/** Completed entitlement check response. */
public record CheckEntitlementResponse(boolean allowed, String reason, String message) {}
