package com.bank.ces.entitlements.domain.repository;

import com.bank.ces.entitlements.domain.model.Usage;
import java.util.List;
import java.util.Optional;

/** Repository contract for daily account usage records. */
public interface UsageRepository {

  /**
   * Saves daily usage for an account.
   *
   * @param usage usage record to store
   */
  void save(Usage usage);

  /**
   * Finds daily usage by account number.
   *
   * @param accountNumber account number
   * @return matching usage record if present
   */
  Optional<Usage> findByAccountNumber(String accountNumber);

  /**
   * Returns all stored usage records.
   *
   * @return list of usage records
   */
  List<Usage> findAll();
}
