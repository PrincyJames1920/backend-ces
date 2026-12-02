package com.bank.ces.entitlements.api.controller;

import com.bank.ces.entitlements.application.dto.ReportQuery;
import com.bank.ces.entitlements.application.dto.ReportResponse;
import com.bank.ces.entitlements.application.service.GetReportsUseCase;
import com.bank.ces.entitlements.domain.exception.UnauthorizedException;
import com.bank.ces.entitlements.domain.model.Session;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only REST controller for the Audit &amp; Reports screen. */
@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Audit trail and operational reports scoped to the caller")
public class ReportController {

  private static final String AUTH_SESSION_ATTR = "authSession";

  private final GetReportsUseCase getReportsUseCase;

  public ReportController(GetReportsUseCase getReportsUseCase) {
    this.getReportsUseCase = getReportsUseCase;
  }

  /**
   * Returns metrics, daily check buckets, and a page of the audit log for the caller's scope. The
   * {@code account} parameter is also accepted as {@code accountNumber}.
   *
   * @param dateRange optional preset: today, 7d, or 30d
   * @param from optional inclusive start date (yyyy-MM-dd)
   * @param to optional inclusive end date (yyyy-MM-dd)
   * @param client optional exact client filter
   * @param account optional exact account number filter
   * @param accountNumber alias for {@code account}
   * @param eventType optional event type name (CHECK, CREATE, EDIT, SIGN_IN, SIGN_OUT)
   * @param page zero-based audit log page index
   * @param size audit log page size (1..100)
   * @param request HTTP request carrying the authenticated session
   * @return composite report response
   */
  @GetMapping
  @Operation(
      operationId = "getReports",
      summary = "Returns metrics, daily check buckets, and audit log rows scoped to the caller")
  public ResponseEntity<ReportResponse> getReports(
      @RequestParam(required = false) String dateRange,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) String client,
      @RequestParam(required = false) String account,
      @RequestParam(required = false) String accountNumber,
      @RequestParam(required = false) String eventType,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      HttpServletRequest request) {
    Session session = requireSession(request);
    ReportQuery query =
        new ReportQuery(
            dateRange,
            from,
            to,
            client,
            account != null && !account.isBlank() ? account : accountNumber,
            eventType,
            page,
            size);
    return ResponseEntity.ok(
        getReportsUseCase.execute(query, session.heldClients(), session.displayName()));
  }

  private Session requireSession(HttpServletRequest request) {
    Session session = (Session) request.getAttribute(AUTH_SESSION_ATTR);
    if (session == null) {
      throw new UnauthorizedException("Authentication required");
    }
    return session;
  }
}
