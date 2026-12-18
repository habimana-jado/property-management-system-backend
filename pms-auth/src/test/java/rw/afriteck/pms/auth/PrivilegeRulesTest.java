package rw.afriteck.pms.auth;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.auth.helpers.PrivilegeRules;
import rw.afriteck.pms.common.exception.ForbiddenException;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PrivilegeRulesTest {

    @Test
    void you_can_grant_what_you_hold() {
        assertThatCode(() -> PrivilegeRules.requireCanGrant(Set.of("A", "B", "C"), Set.of("A", "C")))
                .doesNotThrowAnyException();
    }

    @Test
    void you_cannot_grant_a_permission_you_lack() {
        assertThatThrownBy(() -> PrivilegeRules.requireCanGrant(Set.of("A"), Set.of("A", "STAFF_MANAGE")))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void granting_nothing_is_always_allowed() {
        assertThatCode(() -> PrivilegeRules.requireCanGrant(Set.of(), Set.of())).doesNotThrowAnyException();
    }

    @Test
    void with_nobody_signed_in_there_are_no_authorities() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        org.assertj.core.api.Assertions.assertThat(PrivilegeRules.currentAuthorities()).isEmpty();
    }
}
