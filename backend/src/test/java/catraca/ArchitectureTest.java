package catraca;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import java.util.List;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

@AnalyzeClasses(packages = "catraca", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final List<String> CONTEXTS = List.of("accounts", "ticketing");

    @ArchTest
    static void domainHasNoFrameworkDependency(JavaClasses code) {
        classes().that().resideInAPackage("catraca.*.domain..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java.lang..", "java.util..", "java.time..", "java.math..", "java.nio.charset..",
                        "java.security..", "catraca.shared..", "catraca.*.domain..")
                .check(code);
    }

    @ArchTest
    static void sharedDependsOnlyOnJava(JavaClasses code) {
        classes().that().resideInAPackage("catraca.shared..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "catraca.shared..")
                .check(code);
    }

    @ArchTest
    static void applicationDependsNeitherOnApiNorOnInfrastructure(JavaClasses code) {
        noClasses().that().resideInAPackage("catraca.*.application..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("catraca.*.api..", "catraca.*.infrastructure..", "java.sql..",
                        "org.springframework.jdbc..", "org.springframework.web..")
                .allowEmptyShould(true)
                .check(code);
    }

    @ArchTest
    static void apiNeverCallsInfrastructure(JavaClasses code) {
        noClasses().that().resideInAPackage("catraca.*.api..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("catraca.*.infrastructure..", "java.sql..", "org.springframework.jdbc..")
                .allowEmptyShould(true)
                .check(code);
    }

    @ArchTest
    static void contextsDoNotShareInternals(JavaClasses code) {
        for (String context : CONTEXTS) {
            noClasses().that().resideOutsideOfPackage("catraca." + context + "..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("catraca." + context + ".domain..", "catraca." + context + ".infrastructure..")
                    .check(code);
        }
    }
}
