package com.bank.ces.entitlements.domain.repository;

import com.bank.ces.entitlements.domain.model.AuditEvent;
import java.util.List;
import java.util.Optional;

/** Append-only repository contract for immutable audit events. */
public interface AuditRepository {

  /**
   * Appends an immutable audit event.
   *
   * @param event audit event to record
   * @return saved audit event
   */
  AuditEvent save(AuditEvent event);

  /**
   * Finds an audit event by its identifier.
   *
   * @param id event UUID
   * @return matching audit event if present
   */
  Optional<AuditEvent> findById(String id);

  /**
   * Returns all recorded audit events.
   *
   * @return immutable snapshot of audit events
   */
  List<AuditEvent> findAll();
}
