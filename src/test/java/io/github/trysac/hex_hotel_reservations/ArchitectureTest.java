package io.github.trysac.hex_hotel_reservations;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * ArchUnit tests enforcing the hexagonal layer rules: the domain is free of frameworks,
 * dependencies point inward, ports are interfaces, and adapters are never called by the domain or
 * the application.
 */
@AnalyzeClasses(packages = "io.github.trysac.hex_hotel_reservations")
final class ArchitectureTest {

  private static final String BASE = "io.github.trysac.hex_hotel_reservations";

  @ArchTest
  static final ArchRule DOMAIN_IS_FRAMEWORK_FREE =
      noClasses()
          .that()
          .resideInAPackage(BASE + ".domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "jakarta..",
              "org.postgresql..",
              "org.testcontainers..",
              "com.tngtech..",
              BASE + ".application..",
              BASE + ".adapters..",
              BASE + ".bootstrap..");

  @ArchTest
  static final ArchRule APPLICATION_DEPENDS_ONLY_ON_DOMAIN =
      noClasses()
          .that()
          .resideInAPackage(BASE + ".application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "jakarta..",
              "org.postgresql..",
              "org.testcontainers..",
              "com.tngtech..",
              BASE + ".adapters..",
              BASE + ".bootstrap..");

  @ArchTest
  static final ArchRule ADAPTERS_NEVER_CALL_BOOTSTRAP =
      noClasses()
          .that()
          .resideInAPackage(BASE + ".adapters..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage(BASE + ".bootstrap..");

  @ArchTest
  static final ArchRule PORTS_ARE_INTERFACES =
      classes().that().resideInAPackage(BASE + ".application.port..").should().beInterfaces();
}
