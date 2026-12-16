package com.tigtech.misslaura.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Dependency rules between the backend modules.
 *
 * <pre>
 *   identity  &lt;-  catalog  &lt;-  scheduling  &lt;-  booking  &lt;-  notifications
 *   shared depends on no module; every module may use shared.
 * </pre>
 *
 * When a lower module needs something from a higher one, it publishes an event
 * (shared/events) or owns an interface that the higher module implements.
 */
@AnalyzeClasses(packages = "com.tigtech.misslaura", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleArchitectureTest {

    private static final String BASE = "com.tigtech.misslaura";

    @ArchTest
    static final ArchRule modules_depend_only_in_the_allowed_direction = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("Shared").definedBy(BASE + ".shared..")
            .layer("Identity").definedBy(BASE + ".identity..")
            .layer("Catalog").definedBy(BASE + ".catalog..")
            .layer("Scheduling").definedBy(BASE + ".scheduling..")
            .layer("Booking").definedBy(BASE + ".booking..")
            .layer("Notifications").definedBy(BASE + ".notifications..")
            .whereLayer("Notifications").mayNotBeAccessedByAnyLayer()
            .whereLayer("Booking").mayOnlyBeAccessedByLayers("Notifications")
            .whereLayer("Scheduling").mayOnlyBeAccessedByLayers("Booking", "Notifications")
            .whereLayer("Catalog").mayOnlyBeAccessedByLayers("Scheduling", "Booking", "Notifications")
            .whereLayer("Identity").mayOnlyBeAccessedByLayers("Catalog", "Scheduling", "Booking", "Notifications")
            .whereLayer("Shared").mayOnlyBeAccessedByLayers("Identity", "Catalog", "Scheduling", "Booking", "Notifications");

    @ArchTest
    static final ArchRule modules_are_free_of_cycles = slices()
            .matching(BASE + ".(*)..")
            .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule domain_does_not_depend_on_other_layers = noClasses()
            .that().resideInAPackage(BASE + "..domain..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(BASE + "..application..", BASE + "..infrastructure..", BASE + "..api..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule no_module_uses_another_modules_api = CompositeArchRule
            .of(apiIsPrivateTo("identity"))
            .and(apiIsPrivateTo("catalog"))
            .and(apiIsPrivateTo("scheduling"))
            .and(apiIsPrivateTo("booking"))
            .and(apiIsPrivateTo("notifications"));

    private static ArchRule apiIsPrivateTo(String module) {
        return noClasses()
                .that().resideOutsideOfPackage(BASE + "." + module + "..")
                .should().dependOnClassesThat().resideInAPackage(BASE + "." + module + ".api..")
                .allowEmptyShould(true)
                .as("no class outside " + module + " depends on " + module + ".api");
    }
}
