package com.bank.ces.entitlements.infrastructure.filter;

import com.bank.ces.entitlements.domain.model.Session;
import com.bank.ces.entitlements.domain.repository.SessionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Optional;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Enforces opaque Bearer token authentication on all protected endpoints while permitting
 * unauthenticated auth, health, and OpenAPI documentation routes.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class BearerTokenAuthFilter extends OncePerRequestFilter {

  public static final String AUTH_TOKEN_ATTR = "authToken";
  public static final String AUTH_SESSION_ATTR = "authSession";
  private static final String BEARER_PREFIX = "Bearer ";

  private final SessionRepository sessionRepository;
  private final ObjectMapper objectMapper;

  public BearerTokenAuthFilter(SessionRepository sessionRepository, ObjectMapper objectMapper) {
    this.sessionRepository = sessionRepository;
    this.objectMapper = objectMapper;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
      return true;
    }
    String path = request.getRequestURI();
    String method = request.getMethod();
    if ("POST".equalsIgnoreCase(method)
        && ("/api/v1/auth/sso".equals(path) || "/api/v1/auth/login".equals(path))) {
      return true;
    }
    if ("GET".equalsIgnoreCase(method)
        && ("/api/v1/auth/config".equals(path) || "/actuator/health".equals(path))) {
      return true;
    }
    return path.equals("/swagger-ui.html")
        || path.startsWith("/swagger-ui/")
        || path.startsWith("/v3/api-docs");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String authHeader = request.getHeader("Authorization");
    if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
      writeUnauthorized(request, response);
      return;
    }

    String token = authHeader.substring(BEARER_PREFIX.length()).trim();
    Optional<Session> session = sessionRepository.findByToken(token);
    if (session.isEmpty()) {
      writeUnauthorized(request, response);
      return;
    }

    request.setAttribute(AUTH_TOKEN_ATTR, token);
    request.setAttribute(AUTH_SESSION_ATTR, session.get());
    filterChain.doFilter(request, response);
  }

  private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.UNAUTHORIZED);
    problem.setType(URI.create("about:blank"));
    problem.setTitle("Unauthorized");
    problem.setDetail("Invalid or missing Bearer token");
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("code", "UNAUTHORIZED");
    problem.setProperty("correlationId", MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY));

    response.setStatus(HttpStatus.UNAUTHORIZED.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(response.getWriter(), problem);
  }
}
