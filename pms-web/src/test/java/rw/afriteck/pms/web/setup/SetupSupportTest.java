package rw.afriteck.pms.web.setup;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.BeanPropertyBindingResult;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SetupSupportTest {

    @Test
    void table_numbers_sort_the_way_people_read_them() {
        List<String> sorted = java.util.stream.Stream.of("T10", "T2", "t1", "VIP", "T3")
                .sorted(SetupSupport.TABLE_ORDER).toList();
        assertThat(sorted).containsExactly("t1", "T2", "T3", "T10", "VIP");
    }

    @Test
    void redirect_keeps_the_branch_and_restaurant_and_leaves_out_missing_ones() {
        UUID branch = UUID.randomUUID();
        UUID restaurant = UUID.randomUUID();
        assertThat(SetupSupport.redirect("/tables", branch, restaurant))
                .isEqualTo("redirect:/admin/setup/tables?branchId=" + branch + "&restaurantId=" + restaurant);
        assertThat(SetupSupport.redirect("/restaurants", null, null)).isEqualTo("redirect:/admin/setup/restaurants");
    }

    @Test
    void names_are_compared_ignoring_case_and_surrounding_spaces() {
        assertThat(SetupSupport.sameName(" Grill ", "grill")).isTrue();
        assertThat(SetupSupport.sameName("Grill", "Bar")).isFalse();
        assertThat(SetupSupport.sameName(null, "Bar")).isFalse();
    }

    @Test
    void a_duplicate_restaurant_code_is_reported_on_the_code_field() {
        var result = new BeanPropertyBindingResult(new RestaurantForm(), "form");
        var e = new DataIntegrityViolationException("x", new RuntimeException("violates unique constraint \"uk_restaurant_hotel_code\""));

        assertThat(SetupSupport.rejectDuplicate(e, result)).isTrue();
        assertThat(result.hasFieldErrors("restaurantCode")).isTrue();
    }

    @Test
    void an_unrelated_integrity_failure_is_not_swallowed() {
        var result = new BeanPropertyBindingResult(new RestaurantForm(), "form");
        var e = new DataIntegrityViolationException("x", new RuntimeException("violates foreign key constraint"));

        assertThat(SetupSupport.rejectDuplicate(e, result)).isFalse();
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void the_restaurant_form_upper_cases_the_code_and_treats_blank_as_missing() {
        RestaurantForm f = new RestaurantForm();
        f.setRestaurantCode(" grl ");
        assertThat(f.getRestaurantCode()).isEqualTo("GRL");
        f.setRestaurantCode("   ");
        assertThat(f.getRestaurantCode()).isNull();
    }
}
