package com.bank.ces.entitlements.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ReferenceControllerIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private AuditRepository auditRepository;

  private String signInViaSso() throws Exception {
    MvcResult result =
        mockMvc.perform(post("/api/v1/auth/sso")).andExpect(status().isOk()).andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  @DisplayName("US-003 AC-031: Reference endpoints return clients with channels and deployments")
  void shouldReturnClientsAndDeploymentsWhenAuthenticated() throws Exception {
    String token = signInViaSso();
    int auditBefore = auditRepository.findAll().size();

    mockMvc
        .perform(get("/api/v1/ref/clients").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].clientName").value("Qualia"))
        .andExpect(jsonPath("$[0].channels[0]").value("Qualia Shield"))
        .andExpect(jsonPath("$[1].clientName").value("SoftPro"))
        .andExpect(jsonPath("$[1].channels[0]").value("SoftPro"));

    mockMvc
        .perform(get("/api/v1/ref/deployments").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].deploymentId").value("D1234"))
        .andExpect(jsonPath("$[1].deploymentId").value("D5678"));

    assertThat(auditRepository.findAll()).hasSize(auditBefore);
  }

  @Test
  @DisplayName("US-003 AC-031: Reference endpoints return 401 UNAUTHORIZED when unauthenticated")
  void shouldReturn401WhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/v1/ref/clients"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

    mockMvc
        .perform(get("/api/v1/ref/deployments"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }
}
