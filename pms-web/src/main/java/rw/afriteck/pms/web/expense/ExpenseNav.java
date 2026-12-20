package rw.afriteck.pms.web.expense;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.expense.security.ExpensePermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

/** The Expenses module: vendor bills and payments, vendors, categories and the two reports. */
@Component
class ExpenseNav implements NavContributor {

    @Override
    public String module() { return "expense"; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(
                new NavSectionDef("nav.section.expenseBills", List.of(
                        NavItemDef.of("expenseBills", "zmdi zmdi-receipt", "/expense/bills", Code.BILL_VIEW)
                                .withPrefixes("/expense/bills/"),
                        NavItemDef.of("expenseNewBill", "zmdi zmdi-plus-circle", "/expense/bills/new", Code.BILL_RECORD))),
                new NavSectionDef("nav.section.expenseSetup", List.of(
                        NavItemDef.of("expenseVendors", "zmdi zmdi-truck", "/expense/vendors", Code.VENDOR_VIEW, Code.VENDOR_MANAGE)
                                .withPrefixes("/expense/vendors/"),
                        NavItemDef.of("expenseCategories", "zmdi zmdi-label", "/expense/categories", Code.BILL_VIEW, Code.CATEGORY_MANAGE)
                                .withPrefixes("/expense/categories/"))),
                new NavSectionDef("nav.section.expenseReports", List.of(
                        NavItemDef.of("expensePayables", "zmdi zmdi-time-countdown", "/expense/payables", Code.REPORT_VIEW),
                        NavItemDef.of("expenseSummary", "zmdi zmdi-chart", "/expense/summary", Code.REPORT_VIEW))));
    }
}
