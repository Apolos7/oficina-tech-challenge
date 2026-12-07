package br.com.fiap.oficina;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ArchitectureTests {

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("br.com.fiap.oficina");

    @Test
    void dominioDependeApenasDoDominioEDoJava() {
        classes().that().resideInAPackage("..domain..")
                .should().onlyDependOnClassesThat().resideInAnyPackage(
                        "java..", "br.com.fiap.oficina.domain..")
                .allowEmptyShould(true).check(classes);
    }

    @Test
    void aplicacaoDependeApenasDoNucleoEDoJava() {
        classes().that().resideInAPackage("..application..")
                .should().onlyDependOnClassesThat().resideInAnyPackage(
                        "java..", "br.com.fiap.oficina.domain..", "br.com.fiap.oficina.application..")
                .allowEmptyShould(true).check(classes);
    }

    @Test
    void adaptadoresNaoDependemDeConfiguracaoOuDeOutrosAdaptadores() {
        noClasses().that().resideInAPackage("..adapter..")
                .should().dependOnClassesThat().resideInAnyPackage("..config..", "br.com.fiap.oficina")
                .allowEmptyShould(true).check(classes);
        noClasses().that().resideInAPackage("..adapter.in..")
                .should().dependOnClassesThat().resideInAPackage("..adapter.out..")
                .allowEmptyShould(true).check(classes);
        noClasses().that().resideInAPackage("..adapter.out..")
                .should().dependOnClassesThat().resideInAPackage("..adapter.in..")
                .allowEmptyShould(true).check(classes);
    }
}
