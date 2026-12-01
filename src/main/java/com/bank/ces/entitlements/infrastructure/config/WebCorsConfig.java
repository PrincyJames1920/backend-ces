package com.bank.ces.entitlements.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Configures CORS to allow requests strictly from the local Vite frontend origin. */
@Configuration
public class WebCorsConfig implements WebMvcConfigurer {

  private final String allowedOrigins;

  public WebCorsConfig(
      @Value("${ces.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {
    this.allowedOrigins = allowedOrigins;
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry
        .addMapping("/api/**")
        .allowedOrigins(allowedOrigins)
        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
        .allowedHeaders("Authorization", "Content-Type", "X-Correlation-Id")
        .exposedHeaders("X-Correlation-Id");
  }
}
