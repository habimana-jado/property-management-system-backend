package rw.afriteck.pms.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The subscription module sees only the shared kernel (and its ports); the business modules never reach into it. */
@AnalyzeClasses(packages = "rw.afriteck.pms")
class SubscriptionBoundaryTest {

    @ArchTest
    static final ArchRule subscription_depends_on_no_business_module =
            noClasses().that().resideInAPackage("rw.afriteck.pms.subscription..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "rw.afriteck.pms.auth..", "rw.afriteck.pms.property..", "rw.afriteck.pms.restaurant..",
                            "rw.afriteck.pms.pos..", "rw.afriteck.pms.stock..", "rw.afriteck.pms.payment..",
                            "rw.afriteck.pms.credit..", "rw.afriteck.pms.expense..", "rw.afriteck.pms.platform..",
                            "rw.afriteck.pms.notification..", "rw.afriteck.pms.web..");

    @ArchTest
    static final ArchRule business_modules_use_only_the_ports =
            noClasses().that().resideInAnyPackage(
                            "rw.afriteck.pms.auth..", "rw.afriteck.pms.property..", "rw.afriteck.pms.restaurant..",
                            "rw.afriteck.pms.pos..", "rw.afriteck.pms.stock..", "rw.afriteck.pms.payment..",
                            "rw.afriteck.pms.credit..", "rw.afriteck.pms.expense..", "rw.afriteck.pms.platform..")
                    .should().dependOnClassesThat().resideInAPackage("rw.afriteck.pms.subscription..");
}
