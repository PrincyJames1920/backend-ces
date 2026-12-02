package com.bank.ces.entitlements.api.advice;

import com.bank.ces.entitlements.domain.exception.AdminFallbackDisabledException;
import com.bank.ces.entitlements.domain.exception.DuplicateEntitlementException;
import com.bank.ces.entitlements.domain.exception.ForbiddenClientException;
import com.bank.ces.entitlements.domain.exception.NotFoundException;
import com.bank.ces.entitlements.domain.exception.UnauthorizedException;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Maps domain, validation, and unexpected exceptions to RFC 9457 {@link ProblemDetail}. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  private static final String CORRELATION_ID_KEY = "correlationId";

  @ExceptionHandler(UnauthorizedException.class)
  public ResponseEntity<ProblemDetail> handleUnauthorized(
      UnauthorizedException ex, HttpServletRequest request) {
    log.warn("Unauthorized request on {}: {}", request.getRequestURI(), ex.getMessage());
    return buildProblem(
        HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), ex.getCode(), request);
  }

  @ExceptionHandler(AdminFallbackDisabledException.class)
  public ResponseEntity<ProblemDetail> handleAdminFallbackDisabled(
      AdminFallbackDisabledException ex, HttpServletRequest request) {
    log.warn("Admin fallback login rejected on {}: {}", request.getRequestURI(), ex.getMessage());
    return buildProblem(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage(), ex.getCode(), request);
  }

  @ExceptionHandler(ForbiddenClientException.class)
  public ResponseEntity<ProblemDetail> handleForbiddenClient(
      ForbiddenClientException ex, HttpServletRequest request) {
    log.warn("Forbidden client access on {}: {}", request.getRequestURI(), ex.getMessage());
    return buildProblem(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage(), ex.getCode(), request);
  }

  @ExceptionHandler(NotFoundException.class)
  public ResponseEntity<ProblemDetail> handleNotFound(
      NotFoundException ex, HttpServletRequest request) {
    return buildProblem(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), ex.getCode(), request);
  }

  @ExceptionHandler(DuplicateEntitlementException.class)
  public ResponseEntity<ProblemDetail> handleDuplicateEntitlement(
      DuplicateEntitlementException ex, HttpServletRequest request) {
    log.warn("Duplicate entitlement on {}: {}", request.getRequestURI(), ex.getMessage());
    return buildProblem(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), ex.getCode(), request);
  }

  @ExceptionHandler(ValidationException.class)
  public ResponseEntity<ProblemDetail> handleDomainValidation(
      ValidationException ex, HttpServletRequest request) {
    log.warn("Validation error on {}: {}", request.getRequestURI(), ex.getMessage());
    return buildProblem(
        HttpStatus.BAD_REQUEST, "Validation Error", ex.getMessage(), ex.getCode(), request);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> handleValidation(
      MethodArgumentNotValidException ex, HttpServletRequest request) {
    List<Map<String, String>> fieldErrors =
        ex.getBindingResult().getFieldErrors().stream()
            .map(
                err ->
                    Map.of(
                        "field",
                        err.getField(),
                        "message",
                        err.getDefaultMessage() == null
                            ? "Invalid value"
                            : err.getDefaultMessage()))
            .toList();

    ProblemDetail problem =
        createProblemDetail(
            HttpStatus.BAD_REQUEST,
            "Validation Error",
            "Request validation failed",
            "VALIDATION_ERROR",
            request);
    problem.setProperty("errors", fieldErrors);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> handleUnreadableBody(
      HttpMessageNotReadableException ex, HttpServletRequest request) {
    log.warn("Malformed request body on {}: {}", request.getRequestURI(), ex.getMessage());
    return buildProblem(
        HttpStatus.BAD_REQUEST,
        "Bad Request",
        "Malformed or unreadable request body",
        "VALIDATION_ERROR",
        request);
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ProblemDetail> handleMethodNotSupported(
      HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
    return buildProblem(
        HttpStatus.METHOD_NOT_ALLOWED,
        "Method Not Allowed",
        ex.getMessage(),
        "METHOD_NOT_ALLOWED",
        request);
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ProblemDetail> handleMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
    return buildProblem(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "Unsupported Media Type",
        ex.getMessage(),
        "UNSUPPORTED_MEDIA_TYPE",
        request);
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ProblemDetail> handleNoResourceFound(
      NoResourceFoundException ex, HttpServletRequest request) {
    return buildProblem(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "NOT_FOUND", request);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
    log.error("Unhandled error on {}", request.getRequestURI(), ex);
    return buildProblem(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "Internal Server Error",
        "An unexpected error occurred",
        "INTERNAL_ERROR",
        request);
  }

  private ResponseEntity<ProblemDetail> buildProblem(
      HttpStatus status, String title, String detail, String code, HttpServletRequest request) {
    return ResponseEntity.status(status)
        .body(createProblemDetail(status, title, detail, code, request));
  }

  private ProblemDetail createProblemDetail(
      HttpStatus status, String title, String detail, String code, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatus(status);
    problem.setType(URI.create("about:blank"));
    problem.setTitle(title);
    problem.setDetail(detail);
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("code", code);
    problem.setProperty("correlationId", MDC.get(CORRELATION_ID_KEY));
    return problem;
  }
}
