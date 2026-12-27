        package rw.afriteck.pms.migration;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import rw.afriteck.pms.auth.security.AuthPermissions;
import rw.afriteck.pms.auth.security.DefaultRoles;
import rw.afriteck.pms.credit.security.CreditPermissions;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.subscription.security.SubscriptionPermissions;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.property.security.HotelPermissions;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.stock.web.security.StockPermissions;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionCatalogTest {

    private static Set<String> codesIn(Class<?>... holders) {
        return Arrays.stream(holders)
                .flatMap(holder -> Arrays.stream(holder.getDeclaredFields()))
                .filter(f -> Modifier.isStatic(f.getModifiers()) && f.getType() == String.class)
                .map(f -> {
                    try {
                        f.setAccessible(true);
                        return (String) f.get(null);
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .collect(Collectors.toSet());
    }

    private static Set<String> seededCodes() throws IOException {
        String sql = new String(new ClassPathResource("db/migration/R__permissions.sql")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\\(gen_random_uuid\\(\\),\\s*'([A-Z_]+)'").matcher(sql);
        Set<String> codes = new HashSet<>();
        while (m.find()) {
            codes.add(m.group(1));
        }
        return codes;
    }

    private static Set<String> declaredCodes() {
        return codesIn(RestaurantPermissions.Code.class, PosPermissions.Code.class,
                CreditPermissions.Code.class, AuthPermissions.Code.class,
                HotelPermissions.Code.class, StockPermissions.Code.class,
                ExpensePermissions.Code.class,
                SubscriptionPermissions.Code.class);
    }

    @Test
    void theSeedHoldsExactlyTheDeclaredPermissions() throws IOException {
        assertThat(seededCodes()).containsExactlyInAnyOrderElementsOf(declaredCodes());
    }

    @Test
    void everyRoleTemplateUsesOnlyKnownPermissions() {
        Set<String> used = DefaultRoles.ALL.stream()
                .filter(role -> !role.grantsEverything())
                .flatMap(role -> role.permissionCodes().stream())
                .collect(Collectors.toSet());

        assertThat(declaredCodes()).containsAll(used);
    }
}
