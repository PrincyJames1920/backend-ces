package com.bank.ces.entitlements.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private AuditRepository auditRepository;

  @Test
  @DisplayName("US-001 AC-001: POST /api/v1/auth/sso returns Bearer token, Bank User, and audit")
  void shouldAuthenticateViaMockSsoWhenUnauthenticated() throws Exception {
    int beforeCount = auditRepository.findAll().size();

    MvcResult result =
        mockMvc
            .perform(post("/api/v1/auth/sso"))
            .andExpect(status().isOk())
            .andExpect(header().exists("X-Correlation-Id"))
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.user.displayName").value("Bank User"))
            .andExpect(jsonPath("$.user.role").value("Bank User"))
            .andExpect(jsonPath("$.user.heldClients[0]").value("Qualia"))
            .andExpect(jsonPath("$.user.heldClients[1]").value("SoftPro"))
            .andReturn();

    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(UUID.fromString(json.get("token").asText())).isNotNull();

    List<AuditEvent> events = auditRepository.findAll();
    assertThat(events).hasSize(beforeCount + 1);
    AuditEvent latest = events.get(events.size() - 1);
    assertThat(latest.eventType()).isEqualTo(AuditEventType.SIGN_IN);
    assertThat(latest.method()).isEqualTo("SSO");
    assertThat(latest.result()).isEqualTo("Success");
    assertThat(latest.actor()).isEqualTo("Bank User");
  }

  @Test
  @DisplayName("US-001 AC-002: POST /api/v1/auth/login succeeds with seeded admin credentials")
  void shouldAuthenticateAdminWhenCredentialsAreValid() throws Exception {
    int beforeCount = auditRepository.findAll().size();

    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin@bank.com\",\"password\":\"Password123!\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.user.displayName").value("Admin"))
        .andExpect(jsonPath("$.user.role").value("Admin"))
        .andExpect(jsonPath("$.user.heldClients[0]").value("Qualia"))
        .andExpect(jsonPath("$.user.heldClients[1]").value("SoftPro"));

    List<AuditEvent> events = auditRepository.findAll();
    assertThat(events).hasSize(beforeCount + 1);
    AuditEvent latest = events.get(events.size() - 1);
    assertThat(latest.eventType()).isEqualTo(AuditEventType.SIGN_IN);
    assertThat(latest.method()).isEqualTo("ADMIN");
    assertThat(latest.result()).isEqualTo("Success");
  }

  @Test
  @DisplayName("US-001 AC-003: POST /api/v1/auth/login returns 401 ProblemDetail and Failed audit")
  void shouldReturn401ProblemDetailAndRecordFailedAuditWhenPasswordInvalid() throws Exception {
    int beforeCount = auditRepository.findAll().size();
    String correlationId = "18d80b70-9318-4efb-81da-39d627b7e5df";

    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .header("X-Correlation-Id", correlationId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin@bank.com\",\"password\":\"WrongPassword\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("X-Correlation-Id", correlationId))
        .andExpect(jsonPath("$.type").value("about:blank"))
        .andExpect(jsonPath("$.title").value("Unauthorized"))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.detail").value("Invalid username or password"))
        .andExpect(jsonPath("$.instance").value("/api/v1/auth/login"))
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.correlationId").value(correlationId));

    List<AuditEvent> events = auditRepository.findAll();
    assertThat(events).hasSize(beforeCount + 1);
    AuditEvent latest = events.get(events.size() - 1);
    assertThat(latest.eventType()).isEqualTo(AuditEventType.SIGN_IN);
    assertThat(latest.method()).isEqualTo("ADMIN");
    assertThat(latest.actor()).isEqualTo("admin@bank.com");
    assertThat(latest.result()).isEqualTo("Failed");
    assertThat(latest.correlationId()).isEqualTo(correlationId);
  }

  @Test
  @DisplayName("US-001 AC-004: GET /api/v1/auth/config returns adminFallbackEnabled true")
  void shouldReturnLoginConfigWhenEnabled() throws Exception {
    mockMvc
        .perform(get("/api/v1/auth/config"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.adminFallbackEnabled").value(true));
  }

  @Test
  @DisplayName("US-001 AC-005 AC-006 AC-007: /me and /logout enforce Bearer token lifecycle")
  void shouldEnforceBearerTokenLifecycleWhenCallingMeAndLogout() throws Exception {
    mockMvc
        .perform(get("/api/v1/auth/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.correlationId").isNotEmpty());

    MvcResult ssoResult =
        mockMvc.perform(post("/api/v1/auth/sso")).andExpect(status().isOk()).andReturn();
    String token =
        objectMapper.readTree(ssoResult.getResponse().getContentAsString()).get("token").asText();

    mockMvc
        .perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.displayName").value("Bank User"))
        .andExpect(jsonPath("$.role").value("Bank User"));

    mockMvc
        .perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + token))
        .andExpect(status().isNoContent());

    List<AuditEvent> events = auditRepository.findAll();
    AuditEvent latest = events.get(events.size() - 1);
    assertThat(latest.eventType()).isEqualTo(AuditEventType.SIGN_OUT);
    assertThat(latest.result()).isEqualTo("Success");

    mockMvc
        .perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("US-001 AC-008: Validation errors return 400 ProblemDetail with field errors")
  void shouldReturn400ProblemDetailWhenLoginPayloadBlank() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"\",\"password\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors").isArray())
        .andExpect(jsonPath("$.correlationId").isNotEmpty());
  }

  @Test
  @DisplayName("US-001 AC-008: Malformed JSON returns 400 ProblemDetail with correlationId")
  void shouldReturn400ProblemDetailWhenRequestBodyMalformed() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{malformed-json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.correlationId").isNotEmpty());
  }
}
