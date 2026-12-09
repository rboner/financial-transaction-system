package com.rboner.finance.architecture;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * The packages are business modules (decompose by subdomain). These rules keep them a modular monolith rather
 * than a tangle: dependencies point one way, so any module could later be extracted along its seam.
 */
@AnalyzeClasses(packages = "com.rboner.finance", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundaryTest {

    private static final String ROOT = "com.rboner.finance";

    @ArchTest
    static final ArchRule MODULES_ARE_FREE_OF_CYCLES = slices()
            .matching(ROOT + ".(*)..")
            .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule MODULES_DEPEND_IN_ONE_DIRECTION = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Common").definedBy(ROOT + ".common..")
            .layer("Config").definedBy(ROOT + ".config..")
            .layer("Security").definedBy(ROOT + ".security..")
            .layer("Customer").definedBy(ROOT + ".customer..")
            .layer("Account").definedBy(ROOT + ".account..")
            .layer("Transaction").definedBy(ROOT + ".transaction..")
            .layer("Report").definedBy(ROOT + ".report..")
            .layer("Reconciliation").definedBy(ROOT + ".reconciliation..")
            .layer("Audit").definedBy(ROOT + ".audit..")
            .whereLayer("Audit").mayNotBeAccessedByAnyLayer()
            .whereLayer("Reconciliation").mayNotBeAccessedByAnyLayer()
            .whereLayer("Report").mayNotBeAccessedByAnyLayer()
            .whereLayer("Transaction").mayOnlyBeAccessedByLayers("Report", "Reconciliation")
            .whereLayer("Account").mayOnlyBeAccessedByLayers("Transaction", "Report")
            .whereLayer("Customer").mayOnlyBeAccessedByLayers("Account")
            .whereLayer("Security").mayOnlyBeAccessedByLayers("Customer", "Account", "Transaction", "Report")
            .whereLayer("Config").mayOnlyBeAccessedByLayers("Security", "Transaction", "Report", "Reconciliation");
}
