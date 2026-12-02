package com.bank.ces.entitlements.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class ActuatorAndCorrelationIT {

  @Autowired private MockMvc mockMvc;

  @Test
  @DisplayName("US-001 AC-009: GET /actuator/health returns UP unauthenticated")
  void shouldReturnHealthUpWhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }

  @Test
  @DisplayName("US-001 AC-008: OpenAPI /v3/api-docs and /swagger-ui.html are unauthenticated")
  void shouldPermitSwaggerAndOpenApiRoutesWhenUnauthenticated() throws Exception {
    mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
  }

  @Test
  @DisplayName("US-001 AC-008: X-Correlation-Id is generated when absent and echoed when present")
  void shouldGenerateOrPropagateCorrelationIdWhenHeaderAbsentOrPresent() throws Exception {
    MvcResult generatedResult =
        mockMvc
            .perform(get("/api/v1/auth/config"))
            .andExpect(status().isOk())
            .andExpect(header().exists("X-Correlation-Id"))
            .andReturn();

    String generated = generatedResult.getResponse().getHeader("X-Correlation-Id");
    assertThat(UUID.fromString(generated)).isNotNull();

    String provided = UUID.randomUUID().toString();
    mockMvc
        .perform(get("/api/v1/auth/config").header("X-Correlation-Id", provided))
        .andExpect(status().isOk())
        .andExpect(header().string("X-Correlation-Id", provided));

    MvcResult invalidResult =
        mockMvc
            .perform(get("/api/v1/auth/config").header("X-Correlation-Id", "not-a-uuid"))
            .andExpect(status().isOk())
            .andReturn();
    String replaced = invalidResult.getResponse().getHeader("X-Correlation-Id");
    assertThat(UUID.fromString(replaced)).isNotNull();
    assertThat(replaced).isNotEqualTo("not-a-uuid");
  }
}
