package com.blossom.shop;

import com.blossom.shop.catalog.ProductApi;
import com.blossom.shop.catalog.ProductSnapshot;
import com.blossom.shop.user.UserApi;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.Entity;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(
        packages = "com.blossom.shop",
        importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final DescribedPredicate<JavaClass> CATALOG_INTERNALS =
            new DescribedPredicate<>("catalog internals") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.getPackageName().startsWith("com.blossom.shop.catalog")
                            && !javaClass.getName().equals(ProductApi.class.getName())
                            && !javaClass.getName().equals(ProductSnapshot.class.getName());
                }
            };

    private static final DescribedPredicate<JavaClass> USER_INTERNALS =
            new DescribedPredicate<>("user internals") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.getPackageName().startsWith("com.blossom.shop.user")
                            && !javaClass.getName().equals(UserApi.class.getName());
                }
            };

    @ArchTest
    static final ArchRule sharedDoesNotDependOnFeatureModules = noClasses()
            .that().resideInAPackage("com.blossom.shop.shared..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.blossom.shop.auth..",
                    "com.blossom.shop.catalog..",
                    "com.blossom.shop.orders..",
                    "com.blossom.shop.user..");

    @ArchTest
    static final ArchRule catalogDoesNotDependOnOtherFeatureModules = noClasses()
            .that().resideInAPackage("com.blossom.shop.catalog..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.blossom.shop.auth..",
                    "com.blossom.shop.orders..",
                    "com.blossom.shop.user..");

    @ArchTest
    static final ArchRule userDoesNotDependOnOtherFeatureModules = noClasses()
            .that().resideInAPackage("com.blossom.shop.user..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.blossom.shop.auth..",
                    "com.blossom.shop.catalog..",
                    "com.blossom.shop.orders..");

    @ArchTest
    static final ArchRule ordersDoNotDependOnAuth = noClasses()
            .that().resideInAPackage("com.blossom.shop.orders..")
            .should().dependOnClassesThat().resideInAPackage("com.blossom.shop.auth..");

    @ArchTest
    static final ArchRule ordersUseCatalogApiOnly = noClasses()
            .that().resideInAPackage("com.blossom.shop.orders..")
            .should().dependOnClassesThat(CATALOG_INTERNALS);

    @ArchTest
    static final ArchRule ordersUseUserApiOnly = noClasses()
            .that().resideInAPackage("com.blossom.shop.orders..")
            .should().dependOnClassesThat(USER_INTERNALS);

    @ArchTest
    static final ArchRule controllersDoNotExposeEntities = noClasses()
            .that().areAnnotatedWith(RestController.class)
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class);

    @ArchTest
    static final ArchRule controllersDoNotUseRepositories = noClasses()
            .that().areAnnotatedWith(RestController.class)
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository");

    @ArchTest
    static final ArchRule servicesDoNotUseControllers = noClasses()
            .that().haveSimpleNameEndingWith("Service")
            .should().dependOnClassesThat().areAnnotatedWith(RestController.class);

    @ArchTest
    static final ArchRule moduleSlicesAreFreeOfCycles = slices()
            .matching("com.blossom.shop.(*)..")
            .should().beFreeOfCycles();
}
