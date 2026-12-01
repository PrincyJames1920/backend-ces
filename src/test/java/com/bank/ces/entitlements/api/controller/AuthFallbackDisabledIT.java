package com.bank.ces.entitlements.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "ces.auth.admin-fallback.enabled=false")
@AutoConfigureMockMvc
class AuthFallbackDisabledIT {

  @Autowired private MockMvc mockMvc;

  @Test
  @DisplayName("US-001 AC-004: Disabled admin fallback returns false config and 403 on login")
  void shouldRejectAdminLoginWith403WhenFallbackDisabled() throws Exception {
    mockMvc
        .perform(get("/api/v1/auth/config"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.adminFallbackEnabled").value(false));

    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin@bank.com\",\"password\":\"Password123!\"}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ADMIN_FALLBACK_DISABLED"))
        .andExpect(jsonPath("$.correlationId").isNotEmpty());
  }
}
