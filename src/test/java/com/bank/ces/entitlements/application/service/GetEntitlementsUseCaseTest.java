package com.bank.ces.entitlements.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.dto.EntitlementSearchQuery;
import com.bank.ces.entitlements.application.dto.PagedEntitlementResponse;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.persistence.memory.InMemoryEntitlementRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GetEntitlementsUseCaseTest {

  private InMemoryEntitlementRepository entitlementRepository;
  private GetEntitlementsUseCase useCase;

  @BeforeEach
  void setUp() {
    entitlementRepository = new InMemoryEntitlementRepository();
    useCase = new GetEntitlementsUseCase(entitlementRepository);

    entitlementRepository.save(
        new Entitlement(
            "ACC12345-RTP",
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("25000.00"),
            new BigDecimal("250000.00"),
            "D1234"));
    entitlementRepository.save(
        new Entitlement(
            "ACC4567-RTP",
            "Qualia",
            "4567",
            "Qualia Shield",
            List.of("RTP-Send", "RTP-Receive"),
            PaymentType.RTP,
            new BigDecimal("20000.00"),
            new BigDecimal("750000.00"),
            "D1234"));
    entitlementRepository.save(
        new Entitlement(
            "ACC8901-RTP",
            "SoftPro",
            "8901",
            "SoftPro",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("2500.00"),
            new BigDecimal("250000.00"),
            null));
  }

  @Test
  @DisplayName("US-003 AC-023: Returns all seeded entitlements with scale-2 limits")
  void shouldReturnSeededCatalogWhenUserHoldsAllClients() {
    PagedEntitlementResponse result =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, null, 0, 10),
            List.of("Qualia", "SoftPro"));

    assertThat(result.totalElements()).isEqualTo(3);
    assertThat(result.totalPages()).isEqualTo(1);
    assertThat(result.number()).isZero();
    assertThat(result.size()).isEqualTo(10);
    assertThat(result.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP", "ACC8901-RTP");
    assertThat(result.content().get(0).perTxnLimit()).isEqualByComparingTo("25000.00");
    assertThat(result.content().get(0).perTxnLimit().scale()).isEqualTo(2);
    assertThat(result.content().get(2).deploymentId()).isNull();
  }

  @Test
  @DisplayName("US-003 AC-024: Restricts results to caller's held clients")
  void shouldFilterByHeldClientsWhenUserHoldsSubset() {
    PagedEntitlementResponse result =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, null, 0, 10), List.of("Qualia"));

    assertThat(result.totalElements()).isEqualTo(2);
    assertThat(result.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP");
  }

  @Test
  @DisplayName("US-003 AC-024: Returns empty page when caller holds no clients")
  void shouldReturnEmptyPageWhenHeldClientsEmpty() {
    PagedEntitlementResponse result =
        useCase.execute(new EntitlementSearchQuery(null, null, null, null, null, 0, 10), List.of());

    assertThat(result.totalElements()).isZero();
    assertThat(result.totalPages()).isZero();
    assertThat(result.content()).isEmpty();
  }

  @Test
  @DisplayName(
      "US-003 AC-025: Free-text search matches accountNumber and client case-insensitively")
  void shouldMatchAccountAndClientCaseInsensitivelyWhenSearchProvided() {
    PagedEntitlementResponse byAccount =
        useCase.execute(
            new EntitlementSearchQuery("123", null, null, null, null, 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(byAccount.content()).extracting(EntitlementResponse::id).containsExactly("ACC12345-RTP");

    PagedEntitlementResponse byClient =
        useCase.execute(
            new EntitlementSearchQuery("qualia", null, null, null, null, 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(byClient.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP");
  }

  @Test
  @DisplayName("US-003 AC-026: Evaluates client, channel, and paymentType with AND logic")
  void shouldEvaluateFiltersConjunctivelyWhenMultipleProvided() {
    PagedEntitlementResponse matched =
        useCase.execute(
            new EntitlementSearchQuery(null, "Qualia", "Qualia Shield", "RTP", null, 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(matched.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP");

    PagedEntitlementResponse unknownPaymentType =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, "ACH", null, 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(unknownPaymentType.totalElements()).isZero();
    assertThat(unknownPaymentType.content()).isEmpty();

    PagedEntitlementResponse clientOnly =
        useCase.execute(
            new EntitlementSearchQuery(null, "SoftPro", null, null, null, 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(clientOnly.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC8901-RTP");

    PagedEntitlementResponse channelOnly =
        useCase.execute(
            new EntitlementSearchQuery(null, null, "Qualia Shield", null, null, 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(channelOnly.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP");

    PagedEntitlementResponse mismatchedClientAndChannel =
        useCase.execute(
            new EntitlementSearchQuery(null, "Qualia", "SoftPro", null, null, 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(mismatchedClientAndChannel.totalElements()).isZero();
    assertThat(mismatchedClientAndChannel.content()).isEmpty();
  }

  @Test
  @DisplayName(
      "US-003 AC-027: Sorts full filtered dataset before paging and handles null deploymentId")
  void shouldSortBeforePagingAndHandleNullDeploymentId() {
    PagedEntitlementResponse ascPage0 =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, "perTxnLimit,asc", 0, 1),
            List.of("Qualia", "SoftPro"));
    assertThat(ascPage0.totalElements()).isEqualTo(3);
    assertThat(ascPage0.totalPages()).isEqualTo(3);
    assertThat(ascPage0.content()).extracting(EntitlementResponse::id).containsExactly("ACC8901-RTP");

    PagedEntitlementResponse descAll =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, "perTxnLimit,desc", 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(descAll.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP", "ACC8901-RTP");

    PagedEntitlementResponse byDeployment =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, "deploymentId,asc", 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(byDeployment.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP", "ACC8901-RTP");

    PagedEntitlementResponse byDeploymentDesc =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, "deploymentId,desc", 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(byDeploymentDesc.content())
        .extracting(EntitlementResponse::id)
        .containsExactly("ACC12345-RTP", "ACC4567-RTP", "ACC8901-RTP");

    PagedEntitlementResponse byProductEligibility =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, "productEligibility,desc", 0, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(byProductEligibility.content().get(0).id()).isEqualTo("ACC4567-RTP");
  }

  @Test
  @DisplayName("US-003 AC-028: Rejects unknown sort fields and invalid sort directions")
  void shouldThrowValidationExceptionWhenSortFieldOrDirectionInvalid() {
    assertThatThrownBy(
            () ->
                useCase.execute(
                    new EntitlementSearchQuery(null, null, null, null, "unknownField,asc", 0, 10),
                    List.of("Qualia")))
        .isInstanceOf(ValidationException.class)
        .hasMessage("Invalid sort field");

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new EntitlementSearchQuery(null, null, null, null, "client,sideways", 0, 10),
                    List.of("Qualia")))
        .isInstanceOf(ValidationException.class)
        .hasMessage("Invalid sort field");

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new EntitlementSearchQuery(null, null, null, null, "client,asc,extra", 0, 10),
                    List.of("Qualia")))
        .isInstanceOf(ValidationException.class)
        .hasMessage("Invalid sort field");
  }

  @Test
  @DisplayName("US-003 AC-029: Enforces page >= 0 and size between 1 and 100")
  void shouldRejectOutOfRangePagingParameters() {
    assertThatThrownBy(
            () ->
                useCase.execute(
                    new EntitlementSearchQuery(null, null, null, null, null, -1, 10),
                    List.of("Qualia")))
        .isInstanceOf(ValidationException.class);

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new EntitlementSearchQuery(null, null, null, null, null, 0, 0),
                    List.of("Qualia")))
        .isInstanceOf(ValidationException.class);

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new EntitlementSearchQuery(null, null, null, null, null, 0, 101),
                    List.of("Qualia")))
        .isInstanceOf(ValidationException.class);

    PagedEntitlementResponse outOfBoundsPage =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, null, 5, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(outOfBoundsPage.content()).isEmpty();
    assertThat(outOfBoundsPage.totalElements()).isEqualTo(3);

    PagedEntitlementResponse maxIntPage =
        useCase.execute(
            new EntitlementSearchQuery(null, null, null, null, null, Integer.MAX_VALUE, 10),
            List.of("Qualia", "SoftPro"));
    assertThat(maxIntPage.content()).isEmpty();
    assertThat(maxIntPage.totalElements()).isEqualTo(3);
  }
}
