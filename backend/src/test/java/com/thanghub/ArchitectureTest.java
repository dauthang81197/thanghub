package com.thanghub;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** AD-1: modules depend only on core, never on each other, and core never depends on modules. */
@AnalyzeClasses(packages = "com.thanghub", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {
    private static final String[] BUSINESS = {
        "com.thanghub.expense..", "com.thanghub.task..", "com.thanghub.book..", "com.thanghub.calendar..",
        "com.thanghub.english.."
    };

    @ArchTest
    static final ArchRule coreDoesNotDependOnBusinessModules =
            noClasses().that().resideInAPackage("com.thanghub.core..")
                    .should().dependOnClassesThat().resideInAnyPackage(BUSINESS)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule expenseIsIsolated = isolated("expense", "task", "book", "calendar", "english");

    @ArchTest
    static final ArchRule taskIsIsolated = isolated("task", "expense", "book", "calendar", "english");

    @ArchTest
    static final ArchRule bookIsIsolated = isolated("book", "expense", "task", "calendar", "english");

    @ArchTest
    static final ArchRule calendarIsIsolated = isolated("calendar", "expense", "task", "book", "english");

    @ArchTest
    static final ArchRule englishIsIsolated = isolated("english", "expense", "task", "book", "calendar");

    private static ArchRule isolated(String module, String... others) {
        String[] packages = java.util.Arrays.stream(others).map(o -> "com.thanghub." + o + "..").toArray(String[]::new);
        return noClasses().that().resideInAPackage("com.thanghub." + module + "..")
                .should().dependOnClassesThat().resideInAnyPackage(packages)
                .allowEmptyShould(true);
    }
}
