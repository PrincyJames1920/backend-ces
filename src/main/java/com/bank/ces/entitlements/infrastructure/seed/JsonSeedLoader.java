package com.bank.ces.entitlements.infrastructure.seed;

import com.bank.ces.entitlements.domain.model.Client;
import com.bank.ces.entitlements.domain.model.Deployment;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.Usage;
import com.bank.ces.entitlements.domain.model.User;
import com.bank.ces.entitlements.domain.repository.ClientRepository;
import com.bank.ces.entitlements.domain.repository.DeploymentRepository;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import com.bank.ces.entitlements.domain.repository.UserRepository;
import com.bank.ces.entitlements.infrastructure.seed.AuditSeedSynthesizer.AuditSeedTemplate;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Loads and validates all JSON seed files at application startup, failing fast with an {@link
 * IllegalStateException} if any file is missing, malformed, or violates domain invariants.
 */
@Component
public class JsonSeedLoader implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(JsonSeedLoader.class);
  private static final String DEFAULT_SEED_LOCATION = "classpath:seed/";

  private final ObjectMapper objectMapper;
  private final ResourceLoader resourceLoader;
  private final UserRepository userRepository;
  private final ClientRepository clientRepository;
  private final DeploymentRepository deploymentRepository;
  private final EntitlementRepository entitlementRepository;
  private final UsageRepository usageRepository;
  private final AuditSeedSynthesizer auditSeedSynthesizer;
  private final String seedBaseLocation;

  @Autowired
  public JsonSeedLoader(
      ObjectMapper objectMapper,
      ResourceLoader resourceLoader,
      UserRepository userRepository,
      ClientRepository clientRepository,
      DeploymentRepository deploymentRepository,
      EntitlementRepository entitlementRepository,
      UsageRepository usageRepository,
      AuditSeedSynthesizer auditSeedSynthesizer) {
    this(
        objectMapper,
        resourceLoader,
        userRepository,
        clientRepository,
        deploymentRepository,
        entitlementRepository,
        usageRepository,
        auditSeedSynthesizer,
        DEFAULT_SEED_LOCATION);
  }

  public JsonSeedLoader(
      ObjectMapper objectMapper,
      ResourceLoader resourceLoader,
      UserRepository userRepository,
      ClientRepository clientRepository,
      DeploymentRepository deploymentRepository,
      EntitlementRepository entitlementRepository,
      UsageRepository usageRepository,
      AuditSeedSynthesizer auditSeedSynthesizer,
      String seedBaseLocation) {
    this.objectMapper = objectMapper;
    this.resourceLoader = resourceLoader;
    this.userRepository = userRepository;
    this.clientRepository = clientRepository;
    this.deploymentRepository = deploymentRepository;
    this.entitlementRepository = entitlementRepository;
    this.usageRepository = usageRepository;
    this.auditSeedSynthesizer = auditSeedSynthesizer;
    this.seedBaseLocation = seedBaseLocation;
  }

  @Override
  public void run(ApplicationArguments args) {
    loadAndValidateAll();
  }

  /**
   * Loads and validates all JSON seed files into the in-memory repositories, then synthesizes the
   * relative audit history from the audit seed template.
   */
  public void loadAndValidateAll() {
    List<User> users = readSeedList("users.json", new TypeReference<>() {});
    validateUsers(users);
    users.forEach(userRepository::save);

    List<Client> clients = readSeedList("clients.json", new TypeReference<>() {});
    if (clients.isEmpty()) {
      throw new IllegalStateException("Seed file clients.json must not be empty");
    }
    clients.forEach(clientRepository::save);

    List<Deployment> deployments = readSeedList("deployments.json", new TypeReference<>() {});
    deployments.forEach(deploymentRepository::save);

    List<Entitlement> entitlements = readSeedList("entitlements.json", new TypeReference<>() {});
    validateEntitlements(entitlements);
    entitlements.forEach(entitlementRepository::save);

    List<Usage> usages = readSeedList("usage.json", new TypeReference<>() {});
    usages.forEach(usageRepository::save);

    AuditSeedTemplate auditTemplate = readSeedValue("audit-seed.json", AuditSeedTemplate.class);
    int auditEvents = auditSeedSynthesizer.synthesize(auditTemplate, entitlements);

    log.info(
        "Loaded seed data: {} users, {} clients, {} deployments, {} entitlements, {} usage records,"
            + " {} synthesized audit events",
        users.size(),
        clients.size(),
        deployments.size(),
        entitlements.size(),
        usages.size(),
        auditEvents);
  }

  private void validateUsers(List<User> users) {
    if (users.isEmpty()) {
      throw new IllegalStateException("Seed file users.json must not be empty");
    }
    boolean hasSsoUser = users.stream().anyMatch(user -> "SSO".equalsIgnoreCase(user.authMethod()));
    if (!hasSsoUser) {
      throw new IllegalStateException("Seed file users.json must include an SSO default user");
    }
    for (User user : users) {
      if ("PASSWORD".equalsIgnoreCase(user.authMethod())
          && (user.passwordHash() == null || user.passwordHash().isBlank())) {
        throw new IllegalStateException(
            "Password-authenticated user '" + user.username() + "' is missing passwordHash");
      }
    }
  }

  private void validateEntitlements(List<Entitlement> entitlements) {
    for (Entitlement entitlement : entitlements) {
      if (entitlement.accountNumber() == null || entitlement.accountNumber().isBlank()) {
        throw new IllegalStateException(
            "Entitlement in entitlements.json is missing accountNumber");
      }
      if (entitlement.perTxnLimit() == null
          || entitlement.dailyLimit() == null
          || entitlement.perTxnLimit().compareTo(BigDecimal.ZERO) <= 0
          || entitlement.dailyLimit().compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalStateException(
            "Entitlement '" + entitlement.id() + "' must have positive limits");
      }
      if (entitlement.perTxnLimit().compareTo(entitlement.dailyLimit()) > 0) {
        throw new IllegalStateException(
            "Entitlement '" + entitlement.id() + "' has perTxnLimit greater than dailyLimit");
      }
    }
  }

  private <T> List<T> readSeedList(String filename, TypeReference<List<T>> typeRef) {
    Resource resource = resolveResource(filename);
    try (InputStream inputStream = resource.getInputStream()) {
      List<T> result = objectMapper.readValue(inputStream, typeRef);
      if (result == null) {
        throw new IllegalStateException("Seed file " + filename + " parsed as null");
      }
      return result;
    } catch (IOException ex) {
      throw new IllegalStateException("Failed to parse seed file " + filename, ex);
    }
  }

  private <T> T readSeedValue(String filename, Class<T> type) {
    Resource resource = resolveResource(filename);
    try (InputStream inputStream = resource.getInputStream()) {
      return objectMapper.readValue(inputStream, type);
    } catch (IOException ex) {
      throw new IllegalStateException("Failed to parse seed file " + filename, ex);
    }
  }

  private Resource resolveResource(String filename) {
    String location = seedBaseLocation + filename;
    Resource resource = resourceLoader.getResource(location);
    if (!resource.exists()) {
      throw new IllegalStateException("Required seed file not found: " + location);
    }
    return resource;
  }
}
