package com.bank.ces.entitlements.application.dto;

import com.bank.ces.entitlements.domain.model.PaymentType;
import java.math.BigDecimal;

/** Request DTO for evaluating a payment entitlement check. */
public record CheckEntitlementRequest(
    String accountNumber, String channel, PaymentType paymentType, BigDecimal amount) {}
