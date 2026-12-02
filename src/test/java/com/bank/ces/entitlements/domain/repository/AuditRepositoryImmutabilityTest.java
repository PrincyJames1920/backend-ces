package com.bank.ces.entitlements.domain.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bank.ces.entitlements.api.controller.ReportController;
import com.bank.ces.entitlements.application.service.AuditService;
import com.bank.ces.entitlements.application.service.GetReportsUseCase;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

class AuditRepositoryImmutabilityTest {

  private static final List<String> MUTATING_PREFIXES =
      List.of(
          "update", "delete", "remove", "modify", "purge", "clear", "edit", "overwrite", "replace");

  @Test
  @DisplayName("US-009 AC-092: AuditRepository exposes only save, findById, and findAll")
  void shouldExposeOnlyAppendAndReadOperations() {
    Set<String> methodNames =
        Arrays.stream(AuditRepository.class.getDeclaredMethods())
            .map(Method::getName)
            .collect(Collectors.toSet());

    assertThat(methodNames).containsExactlyInAnyOrder("save", "findById", "findAll");
  }

  @Test
  @DisplayName("US-009 AC-092: Audit services and reports use case declare no edit or delete path")
  void shouldDeclareNoMutatingOperationsInAuditServices() {
    List<Class<?>> types =
        List.of(AuditRepository.class, AuditService.class, GetReportsUseCase.class);

    for (Class<?> type : types) {
      assertThat(declaredMethodNames(type))
          .noneMatch(name -> MUTATING_PREFIXES.stream().anyMatch(name::startsWith));
    }
  }

  @Test
  @DisplayName("US-009 AC-092: Reports endpoint maps only GET with no mutating HTTP mappings")
  void shouldMapOnlyGetOnReportsEndpoint() {
    List<Method> methods = Arrays.asList(ReportController.class.getDeclaredMethods());

    assertThat(methods).noneMatch(method -> method.isAnnotationPresent(PostMapping.class));
    assertThat(methods).noneMatch(method -> method.isAnnotationPresent(PutMapping.class));
    assertThat(methods).noneMatch(method -> method.isAnnotationPresent(DeleteMapping.class));
    assertThat(methods).noneMatch(method -> method.isAnnotationPresent(PatchMapping.class));
    assertThat(methods).anyMatch(method -> method.isAnnotationPresent(GetMapping.class));
  }

  private static List<String> declaredMethodNames(Class<?> type) {
    return Arrays.stream(type.getDeclaredMethods())
        .map(method -> method.getName().toLowerCase(Locale.ROOT))
        .toList();
  }
}
