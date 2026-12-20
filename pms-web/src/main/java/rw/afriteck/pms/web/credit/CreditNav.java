package rw.afriteck.pms.web.credit;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.credit.security.CreditPermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

/** The Customer credit module: customers and their debts, and the aging report. */
@Component
class CreditNav implements NavContributor {

    @Override
    public String module() { return "credit"; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(
                new NavSectionDef("nav.section.creditCustomers", List.of(
                        NavItemDef.of("creditCustomers", "zmdi zmdi-accounts-alt", "/credit/customers",
                                Code.CUSTOMER_VIEW, Code.CUSTOMER_MANAGE))),
                new NavSectionDef("nav.section.creditReports", List.of(
                        NavItemDef.of("creditAging", "zmdi zmdi-time-countdown", "/credit/aging", Code.REPORT_VIEW))));
    }
}
