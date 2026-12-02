package com.bank.ces.entitlements.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.ces.entitlements.domain.model.Session;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.bank.ces.entitlements.domain.repository.SessionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class EntitlementControllerIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private AuditRepository auditRepository;
  @Autowired private SessionRepository sessionRepository;

  private String signInViaSso() throws Exception {
    MvcResult result =
        mockMvc.perform(post("/api/v1/auth/sso")).andExpect(status().isOk()).andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  private String createScopedSession(List<String> heldClients) {
    String token = UUID.randomUUID().toString();
    sessionRepository.save(
        new Session(
            token, "scoped@bank.com", "Scoped User", "Bank User", heldClients, Instant.now()));
    return token;
  }

  @Test
  @DisplayName("US-003 AC-023: GET /api/v1/entitlements returns 3 seeded items with exact limits")
  void shouldReturnSeededCatalogWhenHoldingAllClients() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(get("/api/v1/entitlements").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(1))
        .andExpect(jsonPath("$.number").value(0))
        .andExpect(jsonPath("$.size").value(10))
        .andExpect(jsonPath("$.content[0].id").value("ACC12345-RTP"))
        .andExpect(jsonPath("$.content[0].perTxnLimit").value(25000.00))
        .andExpect(jsonPath("$.content[0].dailyLimit").value(250000.00))
        .andExpect(jsonPath("$.content[0].deploymentId").value("D1234"))
        .andExpect(jsonPath("$.content[1].id").value("ACC4567-RTP"))
        .andExpect(jsonPath("$.content[1].productEligibility[0]").value("RTP-Send"))
        .andExpect(jsonPath("$.content[1].productEligibility[1]").value("RTP-Receive"))
        .andExpect(jsonPath("$.content[2].id").value("ACC8901-RTP"))
        .andExpect(jsonPath("$.content[2].deploymentId").isEmpty());
  }

  @Test
  @DisplayName("US-003 AC-024: GET /api/v1/entitlements restricts results to held clients")
  void shouldRestrictDirectoryToHeldClients() throws Exception {
    String qualiaOnlyToken = createScopedSession(List.of("Qualia"));

    mockMvc
        .perform(get("/api/v1/entitlements").header("Authorization", "Bearer " + qualiaOnlyToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content[0].id").value("ACC12345-RTP"))
        .andExpect(jsonPath("$.content[1].id").value("ACC4567-RTP"));
  }

  @Test
  @DisplayName("US-003 AC-025: Free-text search matches account and client with zero audit events")
  void shouldSearchAccountAndClientWithoutAuditEvents() throws Exception {
    String token = signInViaSso();
    int auditBefore = auditRepository.findAll().size();

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("search", "1234")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value("ACC12345-RTP"));

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("search", "qualia")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2));

    assertThat(auditRepository.findAll()).hasSize(auditBefore);
  }

  @Test
  @DisplayName("US-003 AC-026: Combines client, channel, and paymentType with AND logic")
  void shouldFilterConjunctively() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("client", "Qualia")
                .param("channel", "Qualia Shield")
                .param("paymentType", "RTP")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2));

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("paymentType", "ACH")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0))
        .andExpect(jsonPath("$.content").isEmpty());
  }

  @Test
  @DisplayName(
      "US-003 AC-027: Sorts full dataset before paging and defaults to client,accountNumber")
  void shouldSortBeforePaging() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("sort", "perTxnLimit,asc")
                .param("page", "0")
                .param("size", "1")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(3))
        .andExpect(jsonPath("$.content[0].id").value("ACC8901-RTP"));

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("sort", "deploymentId,asc")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[2].id").value("ACC8901-RTP"));
  }

  @Test
  @DisplayName("US-003 AC-028: Rejects invalid sort field with 400 VALIDATION_ERROR ProblemDetail")
  void shouldReturn400ProblemDetailWhenSortFieldInvalid() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("sort", "unknownField,asc")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.detail").value("Invalid sort field"))
        .andExpect(jsonPath("$.correlationId").isNotEmpty());
  }

  @Test
  @DisplayName("US-003 AC-029: Returns paged metadata under 500ms and rejects invalid page/size")
  void shouldReturnPagedResponseUnder500MsAndRejectInvalidPaging() throws Exception {
    String token = signInViaSso();

    long startNanos = System.nanoTime();
    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("page", "0")
                .param("size", "10")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(1))
        .andExpect(jsonPath("$.number").value(0))
        .andExpect(jsonPath("$.size").value(10));
    long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
    assertThat(elapsedMs).isLessThan(500);

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("page", "-1")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("size", "0")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

    mockMvc
        .perform(
            get("/api/v1/entitlements")
                .param("size", "101")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  @Test
  @DisplayName(
      "US-003 AC-023/AC-030: Entitlement endpoints return 401 UNAUTHORIZED when unauthenticated")
  void shouldReturn401WhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/v1/entitlements"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

    mockMvc
        .perform(get("/api/v1/entitlements/ACC12345-RTP"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("US-003 AC-030: GET /api/v1/entitlements/{id} enforces slug lookup and client scope")
  void shouldLookupBySlugAndReturn404ForMissingOrUnheldClient() throws Exception {
    String token = signInViaSso();
    int auditBefore = auditRepository.findAll().size();

    mockMvc
        .perform(get("/api/v1/entitlements/ACC12345-RTP").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value("ACC12345-RTP"))
        .andExpect(jsonPath("$.client").value("Qualia"))
        .andExpect(jsonPath("$.perTxnLimit").value(25000.00));

    mockMvc
        .perform(get("/api/v1/entitlements/9999-RTP").header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));

    String qualiaOnlyToken = createScopedSession(List.of("Qualia"));
    mockMvc
        .perform(
            get("/api/v1/entitlements/ACC8901-RTP")
                .header("Authorization", "Bearer " + qualiaOnlyToken))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));

    assertThat(auditRepository.findAll()).hasSize(auditBefore);
  }
}
