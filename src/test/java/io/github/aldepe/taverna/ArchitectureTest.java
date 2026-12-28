package io.github.aldepe.taverna;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** The layers of decision 0002. */
@AnalyzeClasses(packages = "io.github.aldepe.taverna", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule THE_DOMAIN_ONLY_KNOWS_JAVA = classes()
            .that()
            .resideInAPackage("..taverna..domain..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "..taverna..domain..", "..taverna.shared..");

    @ArchTest
    static final ArchRule USE_CASES_ONLY_KNOW_THE_DOMAIN = classes()
            .that()
            .resideInAPackage("..taverna..application..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "..taverna..domain..", "..taverna..application..", "..taverna.shared..");

    @ArchTest
    static final ArchRule WHAT_IS_SHARED_ONLY_KNOWS_JAVA = classes()
            .that()
            .resideInAPackage("..taverna.shared..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "..taverna.shared..");

    @ArchTest
    static final ArchRule CONTROLLERS_GO_THROUGH_A_USE_CASE = noClasses()
            .that()
            .resideInAPackage("..infrastructure.rest..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..infrastructure.persistence..");
}
