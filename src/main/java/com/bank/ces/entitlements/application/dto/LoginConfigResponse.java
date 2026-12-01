package com.bank.ces.entitlements.application.dto;

/**
 * Public login configuration response.
 *
 * @param adminFallbackEnabled whether administrator username/password login is enabled
 */
public record LoginConfigResponse(boolean adminFallbackEnabled) {}
