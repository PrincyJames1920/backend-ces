package com.bank.ces.entitlements.domain.repository;

import com.bank.ces.entitlements.domain.model.Entitlement;
import java.util.List;
import java.util.Optional;

/** Repository contract for account entitlements. */
public interface EntitlementRepository {

  /**
   * Saves an entitlement keyed by its composite slug id.
   *
   * @param entitlement entitlement to store
   */
  void save(Entitlement entitlement);

  /**
   * Finds an entitlement by its composite slug id.
   *
   * @param id slug identifier ({accountNumber}-{paymentType})
   * @return matching entitlement if present
   */
  Optional<Entitlement> findById(String id);

  /**
   * Returns all stored entitlements.
   *
   * @return list of entitlements
   */
  List<Entitlement> findAll();
}
