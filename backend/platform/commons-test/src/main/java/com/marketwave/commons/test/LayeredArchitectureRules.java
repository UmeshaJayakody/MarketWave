package com.marketwave.commons.test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * The layering every service follows, checked as a unit test:
 * <pre>
 *   api  -->  application  -->  domain
 *               ^                 ^
 *        infrastructure ----------+
 * </pre>
 * Domain code depends on nothing else in the service; controllers never touch repositories
 * or Kafka directly (the mistake in the first prototype).
 */
public final class LayeredArchitectureRules {

    private LayeredArchitectureRules() {
    }

    public static JavaClasses importService(String basePackage) {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(basePackage);
    }

    public static ArchRule layering(String basePackage) {
        return layeredArchitecture()
                .consideringOnlyDependenciesInLayers()
                .layer("Api").definedBy(basePackage + ".api..")
                .layer("Application").definedBy(basePackage + ".application..")
                .layer("Domain").definedBy(basePackage + ".domain..")
                .layer("Infrastructure").definedBy(basePackage + ".infrastructure..")
                .whereLayer("Api").mayNotBeAccessedByAnyLayer()
                .whereLayer("Application").mayOnlyBeAccessedByLayers("Api", "Infrastructure")
                .whereLayer("Domain").mayOnlyBeAccessedByLayers("Application", "Infrastructure", "Api")
                .whereLayer("Infrastructure").mayNotBeAccessedByAnyLayer()
                .allowEmptyShould(true);
    }

    public static ArchRule domainIsFrameworkFree(String basePackage) {
        return noClasses().that().resideInAPackage(basePackage + ".domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.web..", "org.springframework.kafka..", "jakarta.servlet..")
                .allowEmptyShould(true);
    }
}
