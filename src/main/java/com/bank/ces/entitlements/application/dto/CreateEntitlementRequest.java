package com.bank.ces.entitlements.application.dto;

import com.bank.ces.entitlements.domain.model.PaymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * Request DTO for creating a new entitlement with all mandatory fields.
 *
 * @param client owning client name (mandatory)
 * @param accountNumber digit string preserving leading zeros (mandatory)
 * @param channel originating channel name (mandatory)
 * @param productEligibility eligible products (mandatory, non-empty list)
 * @param paymentType payment rail (mandatory)
 * @param perTxnLimit maximum single-transaction amount (mandatory)
 * @param dailyLimit maximum daily aggregate amount (mandatory)
 * @param deploymentId optional deployment target identifier
 */
public record CreateEntitlementRequest(
    @NotBlank(message = "client is required") String client,
    @NotBlank(message = "accountNumber is required") String accountNumber,
    @NotBlank(message = "channel is required") String channel,
    @NotNull(message = "productEligibility is required") List<String> productEligibility,
    @NotNull(message = "paymentType is required") PaymentType paymentType,
    @NotNull(message = "perTxnLimit is required") BigDecimal perTxnLimit,
    @NotNull(message = "dailyLimit is required") BigDecimal dailyLimit,
    String deploymentId) {}
