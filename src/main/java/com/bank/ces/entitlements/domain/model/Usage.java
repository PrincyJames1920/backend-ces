package com.bank.ces.entitlements.domain.model;

import java.math.BigDecimal;

/**
 * Daily accumulated transaction usage for an account.
 *
 * @param accountNumber account identifier
 * @param usedToday amount already used today
 */
public record Usage(String accountNumber, BigDecimal usedToday) {}
