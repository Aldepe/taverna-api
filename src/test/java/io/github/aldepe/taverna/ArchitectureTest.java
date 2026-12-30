package io.github.aldepe.taverna;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** The layers of decision 0002. */
@AnalyzeClasses(packages = "io.github.aldepe.taverna", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    /** What a module offers to the others is directly in its package. */
    private static final String[] OFFERED_BY_THE_MODULES = {
        "io.github.aldepe.taverna.identity",
        "io.github.aldepe.taverna.campaigns",
        "io.github.aldepe.taverna.catalogue",
        "io.github.aldepe.taverna.dice",
        "io.github.aldepe.taverna.heroes",
        "io.github.aldepe.taverna.images",
        "io.github.aldepe.taverna.live",
        "io.github.aldepe.taverna.rulebook",
        "io.github.aldepe.taverna.story",
        "io.github.aldepe.taverna.tabletop"
    };

    @ArchTest
    static final ArchRule THE_DOMAIN_ONLY_KNOWS_JAVA = classes()
            .that()
            .resideInAPackage("..taverna..domain..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "..taverna..domain..", "..taverna.rulebook..", "..taverna.shared..");

    @ArchTest
    static final ArchRule USE_CASES_ONLY_KNOW_THE_DOMAIN_AND_WHAT_OTHER_MODULES_OFFER = classes()
            .that()
            .resideInAPackage("..taverna..application..")
            .should()
            .onlyDependOnClassesThat(resideInAnyPackage(
                            "java..", "..taverna..domain..", "..taverna..application..", "..taverna.shared..")
                    .or(resideInAnyPackage(OFFERED_BY_THE_MODULES)));

    @ArchTest
    static final ArchRule WHAT_A_MODULE_OFFERS_ONLY_KNOWS_JAVA = classes()
            .that()
            .resideInAnyPackage(OFFERED_BY_THE_MODULES)
            .should()
            .onlyDependOnClassesThat(
                    resideInAnyPackage("java..", "..taverna.shared..").or(resideInAnyPackage(OFFERED_BY_THE_MODULES)));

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
