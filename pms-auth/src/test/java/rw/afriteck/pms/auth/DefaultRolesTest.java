package rw.afriteck.pms.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import rw.afriteck.pms.auth.security.DefaultRole;
import rw.afriteck.pms.auth.security.DefaultRoles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultRolesTest {

    @ParameterizedTest
    @ValueSource(strings = {"CREDIT_GRANT", "CREDIT_WRITE_OFF", "RESTAURANT_BILL_COMP", "RESTAURANT_BILL_VOID_ITEM", "RESTAURANT_BILL_DISCOUNT", "POS_SALE_DISCOUNT",
            "EXPENSE_CATEGORY_MANAGE", "EXPENSE_BILL_CANCEL", "EXPENSE_PAYMENT_VOID", "STOCK_STOCKTAKE_APPROVE", "STOCK_ADJUSTMENT_POST", "STOCK_WRITE_OFF_POST",
            "RESTAURANT_TAKINGS_VIEW_ALL"})
    void sensitivePermissionsStayWithManagersAndAdmins(String permission) {
        List<String> holders = DefaultRoles.ALL.stream()
                .filter(role -> !role.grantsEverything() && role.permissionCodes().contains(permission))
                .map(DefaultRole::name).toList();

        assertThat(holders).containsOnly("MANAGER");
    }

    @Test
    void cashiersMayCancelUnpaidPosSales() {
        // cancel only applies to draft and held sales: no money or stock has moved yet
        List<String> holders = DefaultRoles.ALL.stream()
                .filter(role -> !role.grantsEverything() && role.permissionCodes().contains("POS_SALE_CANCEL"))
                .map(DefaultRole::name).toList();

        assertThat(holders).containsExactlyInAnyOrder("MANAGER", "POS_CASHIER");
    }

    @Test
    void onlyAdminIsSystemDefinedAndGrantsEverything() {
        assertThat(DefaultRoles.ALL).filteredOn(DefaultRole::systemDefined).extracting(DefaultRole::name)
                .containsExactly("ADMIN");
        assertThat(DefaultRoles.ALL).filteredOn(DefaultRole::grantsEverything).extracting(DefaultRole::name)
                .containsExactly("ADMIN");
    }
}
