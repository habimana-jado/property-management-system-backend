package rw.afriteck.pms.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The notification module is a leaf: it knows nothing of the business modules, and they reach it only through the port in pms-common. */
@AnalyzeClasses(packages = "rw.afriteck.pms")
class NotificationBoundaryTest {

    @ArchTest
    static final ArchRule notification_depends_on_no_business_module =
            noClasses().that().resideInAPackage("rw.afriteck.pms.notification..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "rw.afriteck.pms.auth..", "rw.afriteck.pms.property..", "rw.afriteck.pms.restaurant..",
                            "rw.afriteck.pms.pos..", "rw.afriteck.pms.stock..", "rw.afriteck.pms.payment..",
                            "rw.afriteck.pms.credit..", "rw.afriteck.pms.expense..", "rw.afriteck.pms.platform..",
                            "rw.afriteck.pms.web..");

    @ArchTest
    static final ArchRule nobody_depends_on_notification_internals =
            noClasses().that().resideOutsideOfPackage("rw.afriteck.pms.notification..")
                    .should().dependOnClassesThat().resideInAPackage("rw.afriteck.pms.notification..");
}
