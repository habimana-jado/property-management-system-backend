package rw.afriteck.pms.auth.security;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class DefaultRoles {

    private DefaultRoles() {}

    public static final String ADMIN = "ADMIN";

    private static final Set<String> RESTAURANT_ALL = Set.of(
            "RESTAURANT_SETUP_VIEW", "RESTAURANT_SETUP_MANAGE", "RESTAURANT_MENU_PRICE_MANAGE",
            "RESTAURANT_ORDER_PLACE", "RESTAURANT_BILL_VIEW", "RESTAURANT_BILL_REQUEST",
            "RESTAURANT_BILL_PAY", "RESTAURANT_BILL_VOID_ITEM", "RESTAURANT_BILL_COMP", "RESTAURANT_BILL_DISCOUNT",
            "RESTAURANT_TABLE_SPLIT_MERGE", "RESTAURANT_TAKINGS_VIEW_ALL");

    private static final Set<String> POS_ALL = Set.of(
            "POS_CATALOG_VIEW", "POS_CATALOG_MANAGE", "POS_TERMINAL_VIEW", "POS_TERMINAL_MANAGE",
            "POS_SESSION_VIEW", "POS_SESSION_MANAGE", "POS_SALE_VIEW", "POS_SALE_CREATE", "POS_SALE_CANCEL", "POS_SALE_DISCOUNT");

    private static final Set<String> CREDIT_ALL = Set.of(
            "CREDIT_CUSTOMER_VIEW", "CREDIT_CUSTOMER_MANAGE", "CREDIT_GRANT", "CREDIT_RECEIVABLE_VIEW",
            "CREDIT_REPAY", "CREDIT_WRITE_OFF", "CREDIT_REPORT_VIEW");

    private static final Set<String> STOCK_ALL = Set.of(
            "STOCK_CATALOG_VIEW", "STOCK_CATALOG_MANAGE", "STOCK_RECIPE_MANAGE", "STOCK_STORE_MANAGE",
            "STOCK_SETTINGS_MANAGE", "STOCK_VIEW", "STOCK_HISTORY_VIEW", "STOCK_RECEIPT_POST",
            "STOCK_TRANSFER_POST", "STOCK_DAMAGE_REPORT_POST", "STOCK_WRITE_OFF_POST",
            "STOCK_ADJUSTMENT_POST", "STOCK_CONSUMPTION_POST", "STOCK_STOCKTAKE_COUNT",
            "STOCK_STOCKTAKE_APPROVE");

    private static final Set<String> EXPENSE_ALL = Set.of(
            "EXPENSE_VENDOR_VIEW", "EXPENSE_VENDOR_MANAGE", "EXPENSE_CATEGORY_MANAGE", "EXPENSE_BILL_VIEW",
            "EXPENSE_BILL_RECORD", "EXPENSE_BILL_CANCEL", "EXPENSE_PAYMENT_RECORD", "EXPENSE_PAYMENT_VOID",
            "EXPENSE_REPORT_VIEW");

    private static final Set<String> MANAGER_EXTRAS = Set.of(
            "HOTEL_PROFILE_VIEW", "HOTEL_BRANCH_VIEW", "STAFF_VIEW", "STAFF_MANAGE",
            "STAFF_PASSWORD_RESET", "STAFF_ROLE_VIEW");

    @SafeVarargs
    private static Set<String> union(Set<String>... sets) {
        return Arrays.stream(sets).flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
    }

    public static final List<DefaultRole> ALL = List.of(
            new DefaultRole(ADMIN, "Hotel administrator: every permission", true, null),
            new DefaultRole("MANAGER",
                    "Runs operations: restaurant, POS, credit, stock and staff management", false,
                    union(RESTAURANT_ALL, POS_ALL, CREDIT_ALL, STOCK_ALL, EXPENSE_ALL, MANAGER_EXTRAS)),
            new DefaultRole("RESTAURANT_CASHIER",
                    "Takes orders, requests bills and records payments in the restaurant", false,
                    Set.of("RESTAURANT_SETUP_VIEW", "RESTAURANT_ORDER_PLACE", "RESTAURANT_BILL_VIEW",
                            "RESTAURANT_BILL_REQUEST", "RESTAURANT_BILL_PAY", "RESTAURANT_TABLE_SPLIT_MERGE",
                            "CREDIT_CUSTOMER_VIEW")),
            new DefaultRole("WAITER", "Places orders and requests bills", false,
                    Set.of("RESTAURANT_SETUP_VIEW", "RESTAURANT_ORDER_PLACE", "RESTAURANT_BILL_VIEW",
                            "RESTAURANT_BILL_REQUEST")),
            new DefaultRole("POS_CASHIER", "Rings up sales at a POS terminal", false,
                    Set.of("POS_CATALOG_VIEW", "POS_SESSION_VIEW", "POS_SESSION_MANAGE", "POS_SALE_VIEW",
                            "POS_SALE_CREATE", "POS_SALE_CANCEL", "CREDIT_CUSTOMER_VIEW")),
            new DefaultRole("STOREKEEPER", "Receives, moves and counts stock", false,
                    Set.of("STOCK_CATALOG_VIEW", "STOCK_VIEW", "STOCK_HISTORY_VIEW", "STOCK_RECEIPT_POST",
                            "STOCK_TRANSFER_POST", "STOCK_DAMAGE_REPORT_POST", "STOCK_CONSUMPTION_POST",
                            "STOCK_STOCKTAKE_COUNT")),
            new DefaultRole("ACCOUNTANT", "Read-only access to sales, credit and stock figures", false,
                    Set.of("RESTAURANT_SETUP_VIEW", "RESTAURANT_BILL_VIEW", "POS_CATALOG_VIEW",
                            "POS_SESSION_VIEW", "POS_SALE_VIEW", "CREDIT_CUSTOMER_VIEW",
                            "CREDIT_RECEIVABLE_VIEW", "CREDIT_REPORT_VIEW", "STOCK_CATALOG_VIEW",
                            "STOCK_VIEW", "STOCK_HISTORY_VIEW", "HOTEL_PROFILE_VIEW", "HOTEL_BRANCH_VIEW",
                            "EXPENSE_VENDOR_VIEW", "EXPENSE_BILL_VIEW", "EXPENSE_REPORT_VIEW")));
}
