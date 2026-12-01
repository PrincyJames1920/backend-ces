package com.bank.ces.entitlements.application.dto;

/**
 * Authentication response containing the opaque Bearer token and user profile.
 *
 * @param token opaque UUID Bearer token
 * @param user authenticated user profile
 */
public record AuthResult(String token, UserProfile user) {}
