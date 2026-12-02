package com.bank.ces.entitlements.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.ces.entitlements.application.dto.CheckEntitlementResponse;
import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class CheckControllerIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private AuditRepository auditRepository;
  @Autowired private EntitlementRepository entitlementRepository;
  @Autowired private UsageRepository usageRepository;

  private String signInViaSso() throws Exception {
    MvcResult result =
        mockMvc.perform(post("/api/v1/auth/sso")).andExpect(status().isOk()).andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  @DisplayName("US-007 AC-064/070: authenticated check returns ALLOWED")
  void shouldReturnAllowedDecision() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .header("Authorization", "Bearer " + token)
                .header("X-Correlation-Id", "4c7f0b1d-4a4d-4a3e-9eb7-4ce7a6d6d7a1")
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":5000.00}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.allowed").value(true))
        .andExpect(jsonPath("$.reason").value("ALLOWED"))
        .andExpect(jsonPath("$.message").value("Transaction entitled"));
  }

  @Test
  @DisplayName("US-007 AC-065: missing entitlement returns completed denied response")
  void shouldReturnNoEntitlement() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"9999","channel":"Web","paymentType":"RTP","amount":100.00}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.allowed").value(false))
        .andExpect(jsonPath("$.reason").value("NO_ENTITLEMENT"))
        .andExpect(
            jsonPath("$.message")
                .value("No entitlement found for account 9999 and payment type RTP"));
  }

  @Test
  @DisplayName("US-007 AC-066: channel mismatch has exact NOT_ELIGIBLE response")
  void shouldApplyChannelGate() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"1234","channel":"API","paymentType":"RTP","amount":100.00}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.allowed").value(false))
        .andExpect(jsonPath("$.reason").value("NOT_ELIGIBLE"))
        .andExpect(jsonPath("$.message").value("Channel API not entitled"));
  }

  @Test
  @DisplayName("US-007 AC-068/069: exact limit boundaries return stable reason codes")
  void shouldReturnLimitReasons() throws Exception {
    String token = signInViaSso();
    String perTransactionCorrelation = "1b045dac-1a60-41c5-8400-9709992578c9";

    MvcResult perTransactionResult =
        mockMvc
            .perform(
                post("/api/v1/entitlements/check")
                    .header("Authorization", "Bearer " + token)
                    .header("X-Correlation-Id", perTransactionCorrelation)
                    .contentType("application/json")
                    .content(
                        """
                    {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":25001.00}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reason").value("EXCEEDS_PER_TXN_LIMIT"))
            .andExpect(
                jsonPath("$.message")
                    .value("Amount 25001.00 exceeds per-transaction limit of 25000.00"))
            .andReturn();

    AuditEvent perTransactionAudit = auditEventFor(perTransactionCorrelation);
    assertThat(perTransactionAudit.result()).isEqualTo("Denied");
    assertThat(perTransactionAudit.details())
        .containsEntry("decision", "DENIED")
        .containsEntry("reasonCode", "EXCEEDS_PER_TXN_LIMIT")
        .containsEntry("reason", "Amount 25001.00 exceeds per-transaction limit of 25000.00");
    assertThat(perTransactionResult.getResponse().getHeader("X-Correlation-Id"))
        .isEqualTo(perTransactionAudit.correlationId());

    String dailyCorrelation = "dbe32d4e-9f22-4c70-8c47-9b3890a9ca8d";
    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .header("Authorization", "Bearer " + token)
                .header("X-Correlation-Id", dailyCorrelation)
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":15000.00}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reason").value("EXCEEDS_DAILY_LIMIT"))
        .andExpect(
            jsonPath("$.message")
                .value(
                    "Amount 15000.00 would exceed daily limit of 250000.00"
                        + " (current daily usage: 240000.00)"));

    AuditEvent dailyAudit = auditEventFor(dailyCorrelation);
    assertThat(dailyAudit.result()).isEqualTo("Denied");
    assertThat(dailyAudit.details())
        .containsEntry("decision", "DENIED")
        .containsEntry("reasonCode", "EXCEEDS_DAILY_LIMIT")
        .containsEntry(
            "reason",
            "Amount 15000.00 would exceed daily limit of 250000.00"
                + " (current daily usage: 240000.00)");
  }

  @Test
  @DisplayName("US-007 AC-072: repeated checks leave static usage unchanged")
  void shouldNotMutateUsage() throws Exception {
    String token = signInViaSso();
    var usageBefore = usageRepository.findByAccountNumber("1234").orElseThrow().usedToday();
    CheckEntitlementResponse firstResponse = null;

    for (int i = 0; i < 2; i++) {
      MvcResult result =
          mockMvc
              .perform(
                  post("/api/v1/entitlements/check")
                      .header("Authorization", "Bearer " + token)
                      .contentType("application/json")
                      .content(
                          """
                      {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":5000.00}
                      """))
              .andExpect(status().isOk())
              .andExpect(jsonPath("$.allowed").value(true))
              .andReturn();
      CheckEntitlementResponse response =
          objectMapper.readValue(
              result.getResponse().getContentAsString(), CheckEntitlementResponse.class);
      if (firstResponse == null) {
        firstResponse = response;
      } else {
        assertThat(response).isEqualTo(firstResponse);
      }
    }

    assertThat(usageRepository.findByAccountNumber("1234").orElseThrow().usedToday())
        .isEqualByComparingTo(usageBefore);
  }

  @Test
  @DisplayName("US-007 AC-073: completed check writes synchronous immutable CHECK audit")
  void shouldWriteCheckAudit() throws Exception {
    String token = signInViaSso();
    int before = auditRepository.findAll().size();

    MvcResult checkResponse =
        mockMvc
            .perform(
                post("/api/v1/entitlements/check")
                    .header("Authorization", "Bearer " + token)
                    .header("X-Correlation-Id", "not-a-uuid")
                    .contentType("application/json")
                    .content(
                        """
                        {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":5000.00}
                        """))
            .andExpect(status().isOk())
            .andReturn();

    assertThat(auditRepository.findAll()).hasSize(before + 1);
    AuditEvent event =
        auditRepository.findAll().stream()
            .filter(item -> item.eventType() == AuditEventType.CHECK)
            .reduce((first, second) -> second)
            .orElseThrow();
    assertThat(event.id()).matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    assertThat(event.correlationId())
        .isEqualTo(checkResponse.getResponse().getHeader("X-Correlation-Id"))
        .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    assertThat(event.timestamp()).isNotNull();
    assertThat(event.actor()).isNotBlank();
    assertThat(event.result()).isEqualTo("Allowed");
    assertThat(event.clientId()).isEqualTo("Qualia");
    assertThat(event.accountNumber()).isEqualTo("1234");
    assertThat(event.details())
        .containsEntry("decision", "ALLOWED")
        .containsEntry("reasonCode", "ALLOWED")
        .containsEntry("operatorUsername", "user@bank.com")
        .containsEntry("channel", "Qualia Shield")
        .containsEntry("paymentType", "RTP")
        .containsEntry("amount", "5000.00")
        .containsEntry("reason", "Transaction entitled")
        .containsEntry("usedToday", "240000.00");
  }

  @Test
  @DisplayName("US-007 AC-064/065/073: out-of-scope entitlement is masked and audited")
  void shouldMaskOutOfScopeEntitlementAsMissing() throws Exception {
    String token = signInViaSso();
    entitlementRepository.save(
        new Entitlement(
            "7777-RTP",
            "Unheld Client",
            "7777",
            "Web",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("20000.00"),
            "D1234"));
    String correlationId = "83889c01-4c21-445d-8777-1c9790c12e63";
    int auditCountBefore = auditRepository.findAll().size();

    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .header("Authorization", "Bearer " + token)
                .header("X-Correlation-Id", correlationId)
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"7777","channel":"Web","paymentType":"RTP","amount":100.00}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.allowed").value(false))
        .andExpect(jsonPath("$.reason").value("NO_ENTITLEMENT"))
        .andExpect(
            jsonPath("$.message")
                .value("No entitlement found for account 7777 and payment type RTP"));

    assertThat(auditRepository.findAll()).hasSize(auditCountBefore + 1);
    AuditEvent event = auditEventFor(correlationId);
    assertThat(event.eventType()).isEqualTo(AuditEventType.CHECK);
    assertThat(event.result()).isEqualTo("Denied");
    assertThat(event.clientId()).isNull();
    assertThat(event.accountNumber()).isEqualTo("7777");
    assertThat(event.details())
        .containsEntry("decision", "DENIED")
        .containsEntry("reasonCode", "NO_ENTITLEMENT");
  }

  @Test
  @DisplayName("US-007 AC-074: authenticated check completes under 1000ms")
  void shouldCompleteUnderLatencyLimit() throws Exception {
    String token = signInViaSso();
    long start = System.nanoTime();

    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":100.00}
                    """))
        .andExpect(status().isOk());

    long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
    assertThat(elapsedMillis).isLessThan(1000);
  }

  @Test
  @DisplayName("US-007: invalid amounts return 400 without audit")
  void shouldRejectInvalidAmountWithoutAudit() throws Exception {
    String token = signInViaSso();
    int before = auditRepository.findAll().size();

    for (String amount : new String[] {"0", "-1", "1.001", "null"}) {
      mockMvc
          .perform(
              post("/api/v1/entitlements/check")
                  .header("Authorization", "Bearer " + token)
                  .contentType("application/json")
                  .content(
                          """
                      {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":"""
                          + amount
                          + "}"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    assertThat(auditRepository.findAll()).hasSize(before);
  }

  @Test
  @DisplayName("US-007 AC-064: missing required fields return 400 without CHECK audit")
  void shouldRejectMissingRequiredFieldsWithoutAudit() throws Exception {
    String token = signInViaSso();
    int before = auditRepository.findAll().size();
    String[] requests = {
      """
      {"channel":"Qualia Shield","paymentType":"RTP","amount":100.00}
      """,
      """
      {"accountNumber":" ","channel":"Qualia Shield","paymentType":"RTP","amount":100.00}
      """,
      """
      {"accountNumber":"1234","paymentType":"RTP","amount":100.00}
      """,
      """
      {"accountNumber":"1234","channel":" ","paymentType":"RTP","amount":100.00}
      """,
      """
      {"accountNumber":"1234","channel":"Qualia Shield","amount":100.00}
      """,
      """
      {"accountNumber":"1234","channel":"Qualia Shield","paymentType":null,"amount":100.00}
      """
    };

    for (String request : requests) {
      mockMvc
          .perform(
              post("/api/v1/entitlements/check")
                  .header("Authorization", "Bearer " + token)
                  .contentType("application/json")
                  .content(request))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    assertThat(auditRepository.findAll()).hasSize(before);
  }

  @Test
  @DisplayName("US-007: missing authentication returns 401")
  void shouldRequireAuthentication() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"1234","channel":"Qualia Shield","paymentType":"RTP","amount":100.00}
                    """))
        .andExpect(status().isUnauthorized());
  }

  private AuditEvent auditEventFor(String correlationId) {
    return auditRepository.findAll().stream()
        .filter(event -> correlationId.equals(event.correlationId()))
        .findFirst()
        .orElseThrow();
  }
}
