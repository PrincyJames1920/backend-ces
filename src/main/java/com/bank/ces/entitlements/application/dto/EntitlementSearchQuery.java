package com.bank.ces.entitlements.application.dto;

/**
 * Query parameters for listing, searching, filtering, sorting, and paging entitlements.
 *
 * @param search optional free-text substring matched against accountNumber or client
 * @param client optional exact client filter
 * @param channel optional exact channel filter
 * @param paymentType optional payment type filter
 * @param sort optional sort specification ({field}[,{asc|desc}])
 * @param page zero-based page index
 * @param size page size (1..100)
 */
public record EntitlementSearchQuery(
    String search,
    String client,
    String channel,
    String paymentType,
    String sort,
    int page,
    int size) {}
