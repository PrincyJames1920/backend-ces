package com.bank.ces.entitlements.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuration properties controlling administrator fallback authentication. */
@ConfigurationProperties(prefix = "ces.auth.admin-fallback")
public class AuthProperties {

  private boolean enabled = true;

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }
}
