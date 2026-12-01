package com.bank.ces.entitlements.domain.model;

/**
 * Recognized infrastructure deployment target.
 *
 * @param deploymentId unique deployment code (e.g. "D1234")
 * @param name human-readable deployment name
 */
public record Deployment(String deploymentId, String name) {}
