package com.fastfood.network.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ArchitectureRulesTest {

    private final JavaClasses classes = new ClassFileImporter().importPackages("com.fastfood.network");

    @Test
    void domainMustNotDependOnSpringOrJpa() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("org.springframework..", "jakarta.persistence..");
        rule.check(classes);
    }

    @Test
    void domainMustNotDependOnOtherApplicationLayers() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..controller..", "..service..", "..repository..");
        rule.check(classes);
    }

    @Test
    void servicesMustNotDependOnControllers() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..service..")
                .should().dependOnClassesThat()
                .resideInAPackage("..controller..");
        rule.check(classes);
    }

    @Test
    void purchasingServiceMustDependOnRepositoryPortNotJpaAdapter() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..purchasing.service..")
                .should().dependOnClassesThat()
                .resideInAPackage("..purchasing.repository.jpa..");
        rule.check(classes);
    }

    @Test
    void controllerMustNotDependOnRepository() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..controller..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..repository..");
        rule.check(classes);
    }
}
