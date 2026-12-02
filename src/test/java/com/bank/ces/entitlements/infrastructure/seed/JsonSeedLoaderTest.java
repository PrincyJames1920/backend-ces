package com.bank.ces.entitlements.infrastructure.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bank.ces.entitlements.persistence.memory.InMemoryAuditRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryClientRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryDeploymentRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryEntitlementRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryUsageRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryUserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

class JsonSeedLoaderTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  @DisplayName("US-001 AC-010: Valid classpath seed files load into in-memory repositories")
  void shouldLoadAllSeedFilesWhenValid() {
    InMemoryUserRepository userRepo = new InMemoryUserRepository();
    InMemoryClientRepository clientRepo = new InMemoryClientRepository();
    InMemoryDeploymentRepository deploymentRepo = new InMemoryDeploymentRepository();
    InMemoryEntitlementRepository entitlementRepo = new InMemoryEntitlementRepository();
    InMemoryUsageRepository usageRepo = new InMemoryUsageRepository();
    InMemoryAuditRepository auditRepo = new InMemoryAuditRepository();

    JsonSeedLoader loader =
        new JsonSeedLoader(
            objectMapper,
            new DefaultResourceLoader(),
            userRepo,
            clientRepo,
            deploymentRepo,
            entitlementRepo,
            usageRepo,
            new AuditSeedSynthesizer(auditRepo, Clock.systemDefaultZone()));

    loader.loadAndValidateAll();

    assertThat(userRepo.findAll()).hasSize(2);
    assertThat(clientRepo.findAll()).hasSize(2);
    assertThat(deploymentRepo.findAll()).hasSize(2);
    assertThat(entitlementRepo.findAll()).hasSize(3);
    assertThat(usageRepo.findAll()).hasSize(3);
    assertThat(auditRepo.findAll()).isNotEmpty();
  }

  @Test
  @DisplayName("US-001 AC-010: Missing seed file fails fast with IllegalStateException")
  void shouldFailFastWhenSeedFileIsMissing(@TempDir Path tempDir) {
    JsonSeedLoader loader = createLoaderWithLocation(tempDir.toUri().toString());

    assertThatThrownBy(loader::loadAndValidateAll)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Required seed file not found");
  }

  @Test
  @DisplayName("US-001 AC-010: Invalid JSON in seed file fails fast with IllegalStateException")
  void shouldFailFastWhenSeedJsonIsMalformed(@TempDir Path tempDir) throws Exception {
    Files.writeString(tempDir.resolve("users.json"), "{not-valid-json");

    JsonSeedLoader loader = createLoaderWithLocation(tempDir.toUri().toString());

    assertThatThrownBy(loader::loadAndValidateAll)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to parse seed file users.json");
  }

  @Test
  @DisplayName("US-001 AC-010: Seed entitlement with perTxnLimit > dailyLimit fails fast")
  void shouldFailFastWhenPerTxnLimitExceedsDailyLimit(@TempDir Path tempDir) throws Exception {
    Files.writeString(
        tempDir.resolve("users.json"),
        "[{\"username\":\"u\",\"displayName\":\"Bank User\",\"role\":\"Bank User\","
            + "\"authMethod\":\"SSO\",\"heldClients\":[\"Qualia\"]}]");
    Files.writeString(
        tempDir.resolve("clients.json"),
        "[{\"clientId\":\"qualia\",\"clientName\":\"Qualia\",\"channels\":[\"Qualia Shield\"]}]");
    Files.writeString(tempDir.resolve("deployments.json"), "[]");
    Files.writeString(
        tempDir.resolve("entitlements.json"),
        "[{\"id\":\"1234-RTP\",\"client\":\"Qualia\",\"accountNumber\":\"1234\","
            + "\"channel\":\"Qualia Shield\",\"productEligibility\":[\"RTP-Send\"],"
            + "\"paymentType\":\"RTP\",\"perTxnLimit\":50000.00,\"dailyLimit\":10000.00,"
            + "\"deploymentId\":\"D1234\"}]");
    Files.writeString(tempDir.resolve("usage.json"), "[]");
    Files.writeString(
        tempDir.resolve("audit-seed.json"), "{\"dailyVolume\":[],\"canonicalRows\":[]}");

    JsonSeedLoader loader = createLoaderWithLocation(tempDir.toUri().toString());

    assertThatThrownBy(loader::loadAndValidateAll)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("perTxnLimit greater than dailyLimit");
  }

  @Test
  @DisplayName("US-009 AC-084: Audit seed that is not a template object fails fast")
  void shouldFailFastWhenAuditSeedIsNotTemplateObject(@TempDir Path tempDir) throws Exception {
    Files.writeString(
        tempDir.resolve("users.json"),
        "[{\"username\":\"u\",\"displayName\":\"Bank User\",\"role\":\"Bank User\","
            + "\"authMethod\":\"SSO\",\"heldClients\":[\"Qualia\"]}]");
    Files.writeString(
        tempDir.resolve("clients.json"),
        "[{\"clientId\":\"qualia\",\"clientName\":\"Qualia\",\"channels\":[\"Qualia Shield\"]}]");
    Files.writeString(tempDir.resolve("deployments.json"), "[]");
    Files.writeString(tempDir.resolve("entitlements.json"), "[]");
    Files.writeString(tempDir.resolve("usage.json"), "[]");
    Files.writeString(tempDir.resolve("audit-seed.json"), "[]");

    JsonSeedLoader loader = createLoaderWithLocation(tempDir.toUri().toString());

    assertThatThrownBy(loader::loadAndValidateAll)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to parse seed file audit-seed.json");
  }

  private JsonSeedLoader createLoaderWithLocation(String baseLocation) {
    return new JsonSeedLoader(
        objectMapper,
        new DefaultResourceLoader(),
        new InMemoryUserRepository(),
        new InMemoryClientRepository(),
        new InMemoryDeploymentRepository(),
        new InMemoryEntitlementRepository(),
        new InMemoryUsageRepository(),
        new AuditSeedSynthesizer(new InMemoryAuditRepository(), Clock.systemDefaultZone()),
        baseLocation);
  }
}
