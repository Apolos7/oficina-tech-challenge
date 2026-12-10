package br.com.fiap.oficina;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchitectureTests {

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("br.com.fiap.oficina");

    @BeforeEach
    void todasAsClassesDeProducaoDevemSerImportadas() throws Exception {
        Path diretorioClasses = Path.of(OficinaApplication.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI());
        Path pacote = diretorioClasses.resolve("br/com/fiap/oficina");
        Set<String> esperadas;
        try (Stream<Path> arquivos = Files.walk(pacote)) {
            esperadas = arquivos.filter(Files::isRegularFile)
                    .map(diretorioClasses::relativize)
                    .map(Path::toString)
                    .filter(nome -> nome.endsWith(".class") && !nome.endsWith("package-info.class"))
                    .map(nome -> nome.substring(0, nome.length() - ".class".length())
                            .replace(java.io.File.separatorChar, '.'))
                    .collect(Collectors.toSet());
        }
        assertTrue(!esperadas.isEmpty(), "Nenhuma classe de produção encontrada para verificar");
        Set<String> ausentes = esperadas.stream()
                .filter(nome -> !classes.contain(nome))
                .collect(Collectors.toSet());
        assertTrue(ausentes.isEmpty(), () -> "Classes de produção não importadas pelo ArchUnit: " + ausentes);
    }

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
