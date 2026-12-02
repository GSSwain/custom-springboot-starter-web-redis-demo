package io.github.gsswain.demo;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.gsswain.starters.core.test.arch.CoreArchRules;

@AnalyzeClasses(
    packages = "io.github.gsswain.demo",
    importOptions = ImportOption.DoNotIncludeTests.class)
class DemoArchitectureTest {

  @ArchTest
  static void coreArchitectureRulesHold(JavaClasses classes) {
    CoreArchRules.NO_FIELD_INJECTION.check(classes);
    CoreArchRules.NO_STANDARD_STREAMS.check(classes);
    CoreArchRules.NO_JACKSON_2_DATABIND.check(classes);
  }

  @ArchTest
  static final ArchRule noWebFluxInMvcDemo =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAPackage("org.springframework.web.reactive..");

  @ArchTest
  static final ArchRule serviceDoesNotDependOnApi =
      noClasses()
          .that()
          .resideInAPackage("..service..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..api..");
}
