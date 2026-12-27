package com.dcardenasl.apireference;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

@AnalyzeClasses(packages = "com.dcardenasl.apireference", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "com.dcardenasl.apireference.";

    @ArchTest
    static final ArchRule controllersDoNotUseRepositories = noClasses()
            .that()
            .haveSimpleNameEndingWith("Controller")
            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")
            .allowEmptyShould(true);

    /** A feature uses another feature through its service, never through its repository or its controller. */
    @ArchTest
    static final ArchRule featuresDoNotUseRepositoriesOrControllersOfOtherFeatures = classes()
            .should(notDependOnARepositoryOrControllerOfAnotherFeature())
            .allowEmptyShould(true);

    private static ArchCondition<JavaClass> notDependOnARepositoryOrControllerOfAnotherFeature() {
        return new ArchCondition<>("not depend on a Repository or Controller of another feature") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String feature = featureOf(origin);
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    String other = featureOf(target);
                    boolean guarded = target.getSimpleName().endsWith("Repository")
                            || target.getSimpleName().endsWith("Controller");
                    if (guarded && other != null && feature != null && !other.equals(feature)) {
                        events.add(SimpleConditionEvent.violated(origin, dependency.getDescription()));
                    }
                }
            }
        };
    }

    /** The first package segment under the root, or null for classes outside it and for the root package itself. */
    private static String featureOf(JavaClass type) {
        String name = type.getPackageName() + ".";
        if (!name.startsWith(ROOT)) {
            return null;
        }
        return name.substring(ROOT.length()).split("\\.")[0];
    }
}
