package com.bank.ces.entitlements.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.ces.entitlements.domain.model.Usage;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Regression for newly created entitlements failing checks with SYSTEM_ERROR because no usage
 * record existed. Uses its own context so created entitlements do not leak into other IT classes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CreateThenCheckIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UsageRepository usageRepository;

  private String signInViaSso() throws Exception {
    MvcResult result =
        mockMvc.perform(post("/api/v1/auth/sso")).andExpect(status().isOk()).andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  @DisplayName(
      "Bugfix: entitlement created for account 3333 initializes usage and check is ALLOWED")
  void newlyCreatedEntitlementCheckSucceeds() throws Exception {
    String token = signInViaSso();

    mockMvc
        .perform(
            post("/api/v1/entitlements")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(
                    """
                    {"client":"Qualia","accountNumber":"3333","channel":"Qualia Shield",
                     "productEligibility":["RTP-Send"],"paymentType":"RTP",
                     "perTxnLimit":5000.00,"dailyLimit":50000.00,"deploymentId":null}
                    """))
        .andExpect(status().isCreated());

    Usage usage = usageRepository.findByAccountNumber("3333").orElseThrow();
    assertThat(usage.usedToday().signum()).isZero();

    mockMvc
        .perform(
            post("/api/v1/entitlements/check")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(
                    """
                    {"accountNumber":"3333","channel":"Qualia Shield","paymentType":"RTP","amount":2000.00}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.allowed").value(true))
        .andExpect(jsonPath("$.reason").value("ALLOWED"))
        .andExpect(jsonPath("$.message").value("Transaction entitled"));
  }
}
