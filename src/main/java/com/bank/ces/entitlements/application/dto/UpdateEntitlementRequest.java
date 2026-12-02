package com.bank.ces.entitlements.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request DTO for updating an existing entitlement with mutable fields only.
 *
 * @param channel originating channel name (optional)
 * @param productEligibility eligible products (optional)
 * @param perTxnLimit maximum single-transaction amount (optional)
 * @param dailyLimit maximum daily aggregate amount (optional)
 * @param deploymentId optional deployment target identifier (optional)
 */
public record UpdateEntitlementRequest(
    String channel,
    List<String> productEligibility,
    BigDecimal perTxnLimit,
    BigDecimal dailyLimit,
    String deploymentId) {}
