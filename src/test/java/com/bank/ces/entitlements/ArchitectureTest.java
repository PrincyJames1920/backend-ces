package com.bank.ces.entitlements;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;

@AnalyzeClasses(
    packages = "com.bank.ces.entitlements",
    importOptions = ImportOption.DoNotIncludeTests.class)
@DisplayName("US-001 AC-010: Clean Architecture Layering Rules")
class ArchitectureTest {

  @ArchTest
  static final ArchRule domainShouldNotDependOnOuterLayersOrFrameworks =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..application..",
              "..infrastructure..",
              "..persistence..",
              "..api..",
              "org.springframework..",
              "com.fasterxml.jackson..");

  @ArchTest
  static final ArchRule applicationShouldDependOnlyOnDomain =
      noClasses()
          .that()
          .resideInAPackage("..application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..infrastructure..",
              "..persistence..",
              "..api..",
              "org.springframework..",
              "com.fasterxml.jackson..");

  @ArchTest
  static final ArchRule persistenceShouldNotDependOnApiApplicationOrInfrastructure =
      noClasses()
          .that()
          .resideInAPackage("..persistence..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..api..", "..application..", "..infrastructure..");

  @ArchTest
  static final ArchRule infrastructureShouldNotDependOnApi =
      noClasses()
          .that()
          .resideInAPackage("..infrastructure..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..api..");

  @ArchTest
  static final ArchRule apiShouldNotDependOnPersistenceOrInfrastructure =
      noClasses()
          .that()
          .resideInAPackage("..api..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..persistence..", "..infrastructure..");
}
