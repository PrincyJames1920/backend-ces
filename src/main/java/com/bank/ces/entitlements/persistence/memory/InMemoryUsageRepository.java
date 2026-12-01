package com.bank.ces.entitlements.persistence.memory;

import com.bank.ces.entitlements.domain.model.Usage;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Thread-safe in-memory implementation of {@link UsageRepository}. */
@Repository
public class InMemoryUsageRepository implements UsageRepository {

  private final Map<String, Usage> usageByAccount = new ConcurrentHashMap<>();

  @Override
  public void save(Usage usage) {
    usageByAccount.put(usage.accountNumber(), usage);
  }

  @Override
  public Optional<Usage> findByAccountNumber(String accountNumber) {
    if (accountNumber == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(usageByAccount.get(accountNumber));
  }

  @Override
  public List<Usage> findAll() {
    return List.copyOf(usageByAccount.values());
  }
}
