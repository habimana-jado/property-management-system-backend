package rw.afriteck.pms.expense;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import rw.afriteck.pms.expense.controller.ExpenseCategoryController;
import rw.afriteck.pms.expense.controller.ExpenseReportController;
import rw.afriteck.pms.expense.controller.VendorBillController;
import rw.afriteck.pms.expense.controller.VendorController;
import rw.afriteck.pms.expense.security.ExpensePermissions;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Pins who may call what. Adding an endpoint, or changing its permission, has to be a deliberate edit here. */
class ExpenseSecurityTest {

    private static final Class<?>[] CONTROLLERS = {
            VendorController.class, ExpenseCategoryController.class, VendorBillController.class, ExpenseReportController.class};

    private static final Map<String, String> EXPECTED = new HashMap<>();
    static {
        // vendors
        EXPECTED.put("VendorController.create", ExpensePermissions.Has.VENDOR_MANAGE);
        EXPECTED.put("VendorController.update", ExpensePermissions.Has.VENDOR_MANAGE);
        EXPECTED.put("VendorController.activate", ExpensePermissions.Has.VENDOR_MANAGE);
        EXPECTED.put("VendorController.deactivate", ExpensePermissions.Has.VENDOR_MANAGE);
        EXPECTED.put("VendorController.list", ExpensePermissions.Has.VENDOR_VIEW);
        EXPECTED.put("VendorController.search", ExpensePermissions.Has.VENDOR_VIEW);
        EXPECTED.put("VendorController.get", ExpensePermissions.Has.VENDOR_VIEW);
        // categories: listing needs only the bill-view permission, so whoever enters bills can pick a category
        EXPECTED.put("ExpenseCategoryController.list", ExpensePermissions.Has.BILL_VIEW);
        EXPECTED.put("ExpenseCategoryController.create", ExpensePermissions.Has.CATEGORY_MANAGE);
        EXPECTED.put("ExpenseCategoryController.update", ExpensePermissions.Has.CATEGORY_MANAGE);
        EXPECTED.put("ExpenseCategoryController.activate", ExpensePermissions.Has.CATEGORY_MANAGE);
        EXPECTED.put("ExpenseCategoryController.deactivate", ExpensePermissions.Has.CATEGORY_MANAGE);
        // bills and payments: recording a bill, paying it, voiding a payment and cancelling are four separate rights
        EXPECTED.put("VendorBillController.create", ExpensePermissions.Has.BILL_RECORD);
        EXPECTED.put("VendorBillController.list", ExpensePermissions.Has.BILL_VIEW);
        EXPECTED.put("VendorBillController.get", ExpensePermissions.Has.BILL_VIEW);
        EXPECTED.put("VendorBillController.recordPayment", ExpensePermissions.Has.PAYMENT_RECORD);
        EXPECTED.put("VendorBillController.voidPayment", ExpensePermissions.Has.PAYMENT_VOID);
        EXPECTED.put("VendorBillController.cancel", ExpensePermissions.Has.BILL_CANCEL);
        // reports
        EXPECTED.put("ExpenseReportController.payablesAging", ExpensePermissions.Has.REPORT_VIEW);
        EXPECTED.put("ExpenseReportController.summary", ExpensePermissions.Has.REPORT_VIEW);
    }

    private static boolean isEndpoint(Method method) {
        return method.isAnnotationPresent(GetMapping.class)
                || method.isAnnotationPresent(PostMapping.class)
                || method.isAnnotationPresent(PutMapping.class)
                || method.isAnnotationPresent(PatchMapping.class)
                || method.isAnnotationPresent(DeleteMapping.class)
                || method.isAnnotationPresent(RequestMapping.class);
    }

    @Test
    void everyEndpointDeclaresExactlyTheExpectedPermission() {
        Map<String, String> actual = new HashMap<>();
        for (Class<?> controller : CONTROLLERS) {
            for (Method method : controller.getDeclaredMethods()) {
                if (isEndpoint(method)) {
                    PreAuthorize guard = method.getAnnotation(PreAuthorize.class);
                    actual.put(controller.getSimpleName() + "." + method.getName(), guard == null ? "NONE" : guard.value());
                }
            }
        }

        assertThat(actual).containsExactlyInAnyOrderEntriesOf(EXPECTED);
    }

    private static Map<String, String> constants(Class<?> holder) {
        return Arrays.stream(holder.getDeclaredFields())
                .filter(f -> Modifier.isStatic(f.getModifiers()) && f.getType() == String.class)
                .collect(Collectors.toMap(Field::getName, f -> {
                    try {
                        f.setAccessible(true);
                        return (String) f.get(null);
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }));
    }

    @Test
    void everyHasExpressionIsBuiltFromItsCode() {
        Map<String, String> codes = constants(ExpensePermissions.Code.class);
        Map<String, String> expressions = constants(ExpensePermissions.Has.class);

        assertThat(expressions.keySet()).containsExactlyInAnyOrderElementsOf(codes.keySet());
        codes.forEach((name, code) -> assertThat(expressions.get(name)).isEqualTo("hasAuthority('" + code + "')"));
    }

    @Test
    void everyCodeBelongsToTheExpenseModuleAndIsUnique() {
        Map<String, String> codes = constants(ExpensePermissions.Code.class);

        assertThat(codes.values()).allMatch(code -> code.startsWith("EXPENSE_"));
        assertThat(codes.values()).doesNotHaveDuplicates();
        assertThat(codes).hasSize(9);
    }
}
