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
    @ValueSource(strings = {"CREDIT_GRANT", "CREDIT_WRITE_OFF", "RESTAURANT_BILL_COMP", "RESTAURANT_BILL_VOID_ITEM",
            "POS_SALE_CANCEL", "STOCK_STOCKTAKE_APPROVE", "STOCK_ADJUSTMENT_POST", "STOCK_WRITE_OFF_POST"})
    void sensitivePermissionsStayWithManagersAndAdmins(String permission) {
        List<String> holders = DefaultRoles.ALL.stream()
                .filter(role -> !role.grantsEverything() && role.permissionCodes().contains(permission))
                .map(DefaultRole::name).toList();

        assertThat(holders).containsOnly("MANAGER");
    }

    @Test
    void onlyAdminIsSystemDefinedAndGrantsEverything() {
        assertThat(DefaultRoles.ALL).filteredOn(DefaultRole::systemDefined).extracting(DefaultRole::name)
                .containsExactly("ADMIN");
        assertThat(DefaultRoles.ALL).filteredOn(DefaultRole::grantsEverything).extracting(DefaultRole::name)
                .containsExactly("ADMIN");
    }
}
