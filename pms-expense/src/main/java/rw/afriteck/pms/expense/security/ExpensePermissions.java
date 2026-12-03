package rw.afriteck.pms.expense.security;

public final class ExpensePermissions {

    private ExpensePermissions() {}

    /** The values stored in the permissions table. Keep in sync with R__permissions.sql (a test checks it). */
    public static final class Code {
        private Code() {}
        public static final String VENDOR_VIEW      = "EXPENSE_VENDOR_VIEW";
        public static final String VENDOR_MANAGE    = "EXPENSE_VENDOR_MANAGE";
        public static final String CATEGORY_MANAGE  = "EXPENSE_CATEGORY_MANAGE";
        public static final String BILL_VIEW        = "EXPENSE_BILL_VIEW";
        public static final String BILL_RECORD      = "EXPENSE_BILL_RECORD";
        public static final String BILL_CANCEL      = "EXPENSE_BILL_CANCEL";
        public static final String PAYMENT_RECORD   = "EXPENSE_PAYMENT_RECORD";
        public static final String PAYMENT_VOID     = "EXPENSE_PAYMENT_VOID";
        public static final String REPORT_VIEW      = "EXPENSE_REPORT_VIEW";
    }

    /** SpEL expressions for @PreAuthorize. */
    public static final class Has {
        private Has() {}
        public static final String VENDOR_VIEW      = "hasAuthority('" + Code.VENDOR_VIEW + "')";
        public static final String VENDOR_MANAGE    = "hasAuthority('" + Code.VENDOR_MANAGE + "')";
        public static final String CATEGORY_MANAGE  = "hasAuthority('" + Code.CATEGORY_MANAGE + "')";
        public static final String BILL_VIEW        = "hasAuthority('" + Code.BILL_VIEW + "')";
        public static final String BILL_RECORD      = "hasAuthority('" + Code.BILL_RECORD + "')";
        public static final String BILL_CANCEL      = "hasAuthority('" + Code.BILL_CANCEL + "')";
        public static final String PAYMENT_RECORD   = "hasAuthority('" + Code.PAYMENT_RECORD + "')";
        public static final String PAYMENT_VOID     = "hasAuthority('" + Code.PAYMENT_VOID + "')";
        public static final String REPORT_VIEW      = "hasAuthority('" + Code.REPORT_VIEW + "')";
    }
}
