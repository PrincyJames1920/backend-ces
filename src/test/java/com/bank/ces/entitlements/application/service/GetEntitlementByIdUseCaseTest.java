package com.bank.ces.entitlements.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.domain.exception.NotFoundException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.persistence.memory.InMemoryEntitlementRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GetEntitlementByIdUseCaseTest {

  private GetEntitlementByIdUseCase useCase;

  @BeforeEach
  void setUp() {
    InMemoryEntitlementRepository repository = new InMemoryEntitlementRepository();
    repository.save(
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
    repository.save(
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
    useCase = new GetEntitlementByIdUseCase(repository);
  }

  @Test
  @DisplayName("US-003 AC-030: Returns entitlement by slug when client is held")
  void shouldReturnEntitlementWhenSlugExistsAndClientHeld() {
    EntitlementResponse response = useCase.execute("ACC12345-RTP", List.of("Qualia", "SoftPro"));

    assertThat(response.id()).isEqualTo("ACC12345-RTP");
    assertThat(response.client()).isEqualTo("Qualia");
    assertThat(response.perTxnLimit()).isEqualByComparingTo("25000.00");
    assertThat(response.dailyLimit()).isEqualByComparingTo("250000.00");
  }

  @Test
  @DisplayName("US-003 AC-030: Throws NotFoundException when slug missing or client not held")
  void shouldThrowNotFoundWhenMissingOrOutsideHeldClients() {
    assertThatThrownBy(() -> useCase.execute("9999-RTP", List.of("Qualia", "SoftPro")))
        .isInstanceOf(NotFoundException.class);

    assertThatThrownBy(() -> useCase.execute("ACC8901-RTP", List.of("Qualia")))
        .isInstanceOf(NotFoundException.class);
  }
}
