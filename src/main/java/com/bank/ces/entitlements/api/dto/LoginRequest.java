package com.bank.ces.entitlements.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for administrator fallback sign-in.
 *
 * @param username administrator username
 * @param password administrator plaintext password
 */
public record LoginRequest(
    @NotBlank(message = "Username is required") String username,
    @NotBlank(message = "Password is required") String password) {}
