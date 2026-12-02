package com.bank.ces.entitlements.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.ces.entitlements.domain.model.Session;
import com.bank.ces.entitlements.domain.repository.SessionRepository;
import com.fasterxml.jackson.databind.JsonNode;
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
class ReportControllerIT {

  private static final String AUTHORIZATION = "Authorization";

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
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

  private JsonNode reportFor(String token, String query) throws Exception {
    MvcResult result =
        mockMvc
            .perform(get("/api/v1/reports" + query).header(AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString());
  }

  @Test
  @DisplayName("US-009 AC-083: GET /api/v1/reports returns metrics, dailyChecks, and auditLog")
  void shouldReturnCompositeReportForAuthenticatedSession() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(get("/api/v1/reports").header(AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.metrics.totalChecks").isNumber())
        .andExpect(jsonPath("$.metrics.allowed").isNumber())
        .andExpect(jsonPath("$.metrics.denied").isNumber())
        .andExpect(jsonPath("$.metrics.allowedRate").isNumber())
        .andExpect(jsonPath("$.metrics.deniedRate").isNumber())
        .andExpect(jsonPath("$.metrics.limitChanges").isNumber())
        .andExpect(jsonPath("$.metrics.activeEntitlements").isNumber())
        .andExpect(jsonPath("$.dailyChecks.length()").value(7))
        .andExpect(jsonPath("$.dailyChecks[0].date").isString())
        .andExpect(jsonPath("$.dailyChecks[0].allowedCount").isNumber())
        .andExpect(jsonPath("$.dailyChecks[0].deniedCount").isNumber())
        .andExpect(jsonPath("$.auditLog[0].action").isString())
        .andExpect(jsonPath("$.auditLog[0].timestamp").isString())
        .andExpect(jsonPath("$.auditLogTotalElements").isNumber());
  }

  @Test
  @DisplayName("US-009 AC-083: GET /api/v1/reports returns 401 UNAUTHORIZED when unauthenticated")
  void shouldReturn401WhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/v1/reports"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("US-009 AC-089: Filtered request returns only rows satisfying every filter")
  void shouldReturnOnlyRowsMatchingAllFilters() throws Exception {
    String token = signInViaSso();

    JsonNode report = reportFor(token, "?dateRange=30d&client=Qualia&eventType=CHECK&account=1234");

    assertThat(report.get("auditLog").size()).isPositive();
    for (JsonNode row : report.get("auditLog")) {
      assertThat(row.get("clientId").asText()).isEqualTo("Qualia");
      assertThat(row.get("eventType").asText()).isEqualTo("CHECK");
      assertThat(row.get("accountNumber").asText()).isEqualTo("1234");
    }
  }

  @Test
  @DisplayName("US-009 AC-089: accountNumber is accepted as an alias for account")
  void shouldAcceptAccountNumberAlias() throws Exception {
    String token = signInViaSso();

    JsonNode report = reportFor(token, "?dateRange=30d&eventType=CHECK&accountNumber=1234");

    assertThat(report.get("auditLog").size()).isPositive();
    for (JsonNode row : report.get("auditLog")) {
      assertThat(row.get("accountNumber").asText()).isEqualTo("1234");
    }
  }

  @Test
  @DisplayName("US-009 AC-087: Sign-in rows in the report belong only to the signed-in user")
  void shouldReturnOnlyCallerSignInRows() throws Exception {
    String token = signInViaSso();

    JsonNode report = reportFor(token, "?eventType=SIGN_IN");

    assertThat(report.get("auditLog").size()).isPositive();
    for (JsonNode row : report.get("auditLog")) {
      assertThat(row.get("user").asText()).isEqualTo("Bank User");
    }
  }

  @Test
  @DisplayName("US-009 AC-086: Qualia-scoped session receives no SoftPro rows")
  void shouldExcludeSoftProRowsForQualiaOnlySession() throws Exception {
    String qualiaToken = createScopedSession(List.of("Qualia"));

    JsonNode report = reportFor(qualiaToken, "?dateRange=30d");

    assertThat(report.get("auditLog").size()).isPositive();
    for (JsonNode row : report.get("auditLog")) {
      assertThat(row.get("clientId").isNull() ? "" : row.get("clientId").asText())
          .isNotEqualTo("SoftPro");
    }
  }

  @Test
  @DisplayName("US-009 AC-088: Malformed from date returns 400 VALIDATION_ERROR ProblemDetail")
  void shouldReturn400ForMalformedDate() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            get("/api/v1/reports")
                .param("from", "2026-13-01")
                .header(AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.correlationId").isNotEmpty());
  }
}
