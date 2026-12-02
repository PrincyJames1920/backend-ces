package com.bank.ces.entitlements.application.dto;

/**
 * Query parameters for the Audit &amp; Reports endpoint. Raw request values are validated by the
 * use case.
 *
 * @param dateRange optional preset: {@code today}, {@code 7d}, or {@code 30d}; defaults to 7d
 * @param from optional inclusive start date (ISO yyyy-MM-dd)
 * @param to optional inclusive end date (ISO yyyy-MM-dd)
 * @param client optional exact client filter
 * @param account optional exact account number filter
 * @param eventType optional audit event type name (e.g. {@code CHECK})
 * @param page zero-based audit log page index
 * @param size audit log page size (1..100)
 */
public record ReportQuery(
    String dateRange,
    String from,
    String to,
    String client,
    String account,
    String eventType,
    int page,
    int size) {}
